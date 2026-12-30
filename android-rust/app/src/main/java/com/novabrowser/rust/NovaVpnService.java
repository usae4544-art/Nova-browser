package com.novabrowser.rust;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real Android VpnService local DNS TUN forwarder backed by pure Rust NetShield (222K+ rules).
 * Inspects IPv4/UDP port-53 packets in Rust; blocked ad/tracker domains get an instant
 * Rust-synthesized NXDOMAIN reply with zero JVM GC allocation.
 */
public class NovaVpnService extends VpnService {

    public static final String ACTION_START = "com.novabrowser.rust.VPN_START";
    public static final String ACTION_STOP = "com.novabrowser.rust.VPN_STOP";
    public static final String EXTRA_DNS = "dns_server";

    private static final String CHANNEL_ID = "nova_rust_vpn";
    private static final int NOTIF_ID = 4101;

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static final AtomicLong QUERIES = new AtomicLong(0);
    private static final AtomicLong BLOCKED = new AtomicLong(0);
    private static volatile String lastBlocked = "";
    private static volatile String currentDns = "1.1.1.1";

    private ParcelFileDescriptor tunInterface;
    private Thread workerThread;

    // Implemented in pure Rust (crates/nova-app/src/android_bridge.rs)
    private static native byte[] nativeFilterTunDns(byte[] ipv4Packet);
    private static native String nativeExtractDnsDomain(byte[] ipv4Packet);
    private static native void nativeOnVpnStats(boolean active, long queries, long blocked, String lastBlocked);

    public static boolean isRunning() {
        return RUNNING.get();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action)) {
            stopVpnTunnel();
            stopSelf();
            return START_NOT_STICKY;
        }
        String dns = intent != null ? intent.getStringExtra(EXTRA_DNS) : null;
        if (dns != null && !dns.trim().isEmpty()) {
            currentDns = dns.trim();
        }
        startVpnTunnel();
        return START_STICKY;
    }

    private void startVpnTunnel() {
        if (RUNNING.getAndSet(true)) {
            return;
        }
        ensureChannel();
        Notification notif = buildNotification("NetShield DNS active (" + currentDns + ")");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }

        try {
            Builder builder = new Builder()
                    .setSession("Nova Rust NetShield")
                    .addAddress("10.0.0.2", 32)
                    .addDnsServer(currentDns)
                    .addRoute(currentDns, 32)
                    .setMtu(1500);
            try {
                builder.addDisallowedApplication(getPackageName());
            } catch (Exception ignored) {
            }
            tunInterface = builder.establish();
            if (tunInterface == null) {
                RUNNING.set(false);
                nativeOnVpnStats(false, QUERIES.get(), BLOCKED.get(), lastBlocked);
                stopSelf();
                return;
            }
            nativeOnVpnStats(true, QUERIES.get(), BLOCKED.get(), lastBlocked);
            workerThread = new Thread(this::runPacketLoop, "NovaRustVpnLoop");
            workerThread.start();
        } catch (Exception e) {
            RUNNING.set(false);
            nativeOnVpnStats(false, QUERIES.get(), BLOCKED.get(), lastBlocked);
            stopSelf();
        }
    }

    private void runPacketLoop() {
        if (tunInterface == null) return;
        FileInputStream in = new FileInputStream(tunInterface.getFileDescriptor());
        FileOutputStream out = new FileOutputStream(tunInterface.getFileDescriptor());
        byte[] buf = new byte[2048];
        try (DatagramSocket upstream = new DatagramSocket()) {
            protect(upstream);
            upstream.setSoTimeout(3000);
            InetAddress dnsAddr = InetAddress.getByName(currentDns);

            while (RUNNING.get() && !Thread.currentThread().isInterrupted()) {
                int len = in.read(buf);
                if (len <= 0) continue;
                byte[] pkt = Arrays.copyOf(buf, len);

                String domain = nativeExtractDnsDomain(pkt);
                if (domain == null || domain.isEmpty()) {
                    continue;
                }
                long q = QUERIES.incrementAndGet();

                // Pure Rust 222K+ rule NetShield check -> returns NXDOMAIN IPv4/UDP reply if blocked
                byte[] nxReply = nativeFilterTunDns(pkt);
                if (nxReply != null && nxReply.length > 0) {
                    long b = BLOCKED.incrementAndGet();
                    lastBlocked = domain;
                    synchronized (this) {
                        out.write(nxReply);
                        out.flush();
                    }
                    nativeOnVpnStats(true, q, b, lastBlocked);
                    continue;
                }

                // Forward allowed UDP DNS payload safely over protected socket
                int ihl = (pkt[0] & 0x0F) * 4;
                if (len <= ihl + 8) continue;
                byte[] dnsQuery = Arrays.copyOfRange(pkt, ihl + 8, len);
                try {
                    upstream.send(new DatagramPacket(dnsQuery, dnsQuery.length, dnsAddr, 53));
                    byte[] respBuf = new byte[1500];
                    DatagramPacket respPkt = new DatagramPacket(respBuf, respBuf.length);
                    upstream.receive(respPkt);
                    byte[] ipReply = wrapIpv4UdpReply(pkt, ihl, respBuf, respPkt.getLength());
                    synchronized (this) {
                        out.write(ipReply);
                        out.flush();
                    }
                } catch (Exception ignored) {
                }

                if (q % 5 == 0) {
                    nativeOnVpnStats(true, q, BLOCKED.get(), lastBlocked);
                }
            }
        } catch (Exception ignored) {
        } finally {
            stopVpnTunnel();
        }
    }

    private byte[] wrapIpv4UdpReply(byte[] req, int ihl, byte[] dnsResp, int respLen) {
        int udpLen = 8 + respLen;
        int totalLen = 20 + udpLen;
        byte[] out = new byte[totalLen];
        out[0] = 0x45;
        out[2] = (byte) ((totalLen >> 8) & 0xFF);
        out[3] = (byte) (totalLen & 0xFF);
        out[6] = 0x40;
        out[8] = 64;
        out[9] = 17;
        // Swap src <-> dst IP
        System.arraycopy(req, 16, out, 12, 4);
        System.arraycopy(req, 12, out, 16, 4);
        int sum = 0;
        for (int i = 0; i < 20; i += 2) {
            sum += ((out[i] & 0xFF) << 8) | (out[i + 1] & 0xFF);
        }
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        int cksum = ~sum & 0xFFFF;
        out[10] = (byte) ((cksum >> 8) & 0xFF);
        out[11] = (byte) (cksum & 0xFF);

        // Swap src <-> dst UDP ports
        out[20] = req[ihl + 2];
        out[21] = req[ihl + 3];
        out[22] = req[ihl];
        out[23] = req[ihl + 1];
        out[24] = (byte) ((udpLen >> 8) & 0xFF);
        out[25] = (byte) (udpLen & 0xFF);
        System.arraycopy(dnsResp, 0, out, 28, respLen);
        return out;
    }

    private void stopVpnTunnel() {
        RUNNING.set(false);
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
        if (tunInterface != null) {
            try {
                tunInterface.close();
            } catch (Exception ignored) {
            }
            tunInterface = null;
        }
        nativeOnVpnStats(false, QUERIES.get(), BLOCKED.get(), lastBlocked);
        stopForeground(STOP_FOREGROUND_REMOVE);
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Nova Rust NetShield VPN",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String text) {
        Intent open = new Intent(this, NovaActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return b.setContentTitle("Nova Rust Shield")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onDestroy() {
        stopVpnTunnel();
        super.onDestroy();
    }
}
