package com.ibrahim.privatednstoggle;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Build;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** One uncached DNS query via certificate-verified DNS-over-TLS, never on the UI thread. */
final class DnsOverTls {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TIMEOUT_MS = 3500;
    // Android resolver APIs have no caller-specified timeout. Bound the wait and
    // the number of outstanding resolver threads, including stuck lookups.
    private static final ThreadPoolExecutor BOOTSTRAP = new ThreadPoolExecutor(1, 1,
            0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1), r -> {
                Thread thread = new Thread(r, "pdt-dns-bootstrap");
                thread.setDaemon(true);
                return thread;
            });
    private static final ScheduledThreadPoolExecutor DEADLINES = new ScheduledThreadPoolExecutor(1, r -> {
        Thread thread = new Thread(r, "pdt-dns-deadline");
        thread.setDaemon(true);
        return thread;
    });
    static { DEADLINES.setRemoveOnCancelPolicy(true); }
    private DnsOverTls() { }

    static long measure(Context c, String expectedHost, Network expectedNetwork) {
        if (Build.VERSION.SDK_INT < 28 || expectedNetwork == null
                || !DnsProfiles.isValidHostname(expectedHost)) return -1;
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null || !expectedNetwork.equals(cm.getActiveNetwork())) return -1;
            LinkProperties lp = cm.getLinkProperties(expectedNetwork);
            String active = lp == null ? null : lp.getPrivateDnsServerName();
            if (lp == null || !lp.isPrivateDnsActive() || active == null
                    || !active.trim().equalsIgnoreCase(expectedHost.trim())) return -1;
            String host = expectedHost.trim().toLowerCase(Locale.ROOT);
            // Bootstrap resolves the provider address, not the timed question.
            Future<InetAddress[]> lookup = BOOTSTRAP.submit(() -> expectedNetwork.getAllByName(host));
            InetAddress[] addresses;
            try {
                addresses = lookup.get(TIMEOUT_MS, TimeUnit.MILLISECONDS);
            } finally {
                if (!lookup.isDone()) lookup.cancel(true);
                BOOTSTRAP.purge();
            }
            int id = RANDOM.nextInt(65536);
            byte[] query = DnsPacket.query(id, DnsPacket.queryName(RANDOM.nextLong()));
            for (int i = 0; i < Math.min(addresses.length, 2); i++) {
                try (Socket plain = new Socket()) {
                    ScheduledFuture<?> deadline = DEADLINES.schedule(() -> {
                        try { plain.close(); } catch (IOException ignored) { }
                    }, 10, TimeUnit.SECONDS);
                    try {
                        expectedNetwork.bindSocket(plain);
                        plain.connect(new InetSocketAddress(addresses[i], 853), TIMEOUT_MS);
                        plain.setSoTimeout(TIMEOUT_MS);
                        SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                        try (SSLSocket tls = (SSLSocket) factory.createSocket(plain, host, 853, true)) {
                            tls.setSoTimeout(TIMEOUT_MS);
                            SSLParameters params = tls.getSSLParameters();
                            params.setEndpointIdentificationAlgorithm("HTTPS");
                            tls.setSSLParameters(params);
                            tls.startHandshake();
                            DataOutputStream out = new DataOutputStream(tls.getOutputStream());
                            DataInputStream in = new DataInputStream(tls.getInputStream());
                            long start = System.nanoTime();
                            out.writeShort(query.length); out.write(query); out.flush();
                            int length = in.readUnsignedShort();
                            if (length < 12 || length > 65535) throw new IOException("Bad DNS length");
                            byte[] response = new byte[length];
                            in.readFully(response);
                            long ms = (System.nanoTime() - start + 500_000L) / 1_000_000L;
                            if (DnsPacket.validResponse(response, id, query)) return ms;
                        }
                    } finally { deadline.cancel(false); }
                } catch (IOException ignored) { /* Try another resolved address. */ }
            }
        } catch (Exception ignored) { /* No usable network, DNS, or verified TLS. */ }
        return -1;
    }
}
