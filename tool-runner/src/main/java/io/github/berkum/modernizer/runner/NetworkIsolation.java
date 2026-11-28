package io.github.berkum.modernizer.runner;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cuts the original code off from remote hosts while the cases run, and records that it tried.
 * <p>A rule that calls a remote service (a web API, an update check) gives a result that depends on the
 * service, its data and its rate limits: never a reference. Every connection to a host other than the
 * local machine goes through a proxy that does not exist, so it fails at once and the same way every
 * time, and the case is marked. Local connections (an embedded database server) are left alone.
 * <p>Covers what goes through the default {@link ProxySelector}: {@code URLConnection} and
 * {@code java.net.Socket}. An {@code HttpClient} built without a proxy selector is not seen.
 */
final class NetworkIsolation extends ProxySelector {

    /** The discard port of the local machine: nothing listens there, the connection is refused. */
    static final InetSocketAddress NOWHERE = new InetSocketAddress("127.0.0.1", 9);

    private static final AtomicBoolean ATTEMPTED = new AtomicBoolean();
    private static boolean installed;

    private final ProxySelector local;

    private NetworkIsolation(ProxySelector local) {
        this.local = local;
    }

    static synchronized void install() {
        if (!installed) {
            ProxySelector.setDefault(new NetworkIsolation(ProxySelector.getDefault()));
            installed = true;
        }
    }

    static void reset() {
        ATTEMPTED.set(false);
    }

    /** Whether the code tried to reach a remote host since the last {@link #reset()}. */
    static boolean attempted() {
        return ATTEMPTED.get();
    }

    @Override
    public List<Proxy> select(URI uri) {
        if (isLocal(uri.getHost())) {
            return local == null ? Collections.singletonList(Proxy.NO_PROXY) : local.select(uri);
        }
        ATTEMPTED.set(true);
        return Collections.singletonList(new Proxy(Proxy.Type.SOCKS, NOWHERE));
    }

    @Override
    public void connectFailed(URI uri, SocketAddress address, IOException failure) {
        // Expected for the remote hosts: nothing to do
    }

    static boolean isLocal(String host) {
        if (host == null) {
            return true;
        }
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals("localhost") || h.startsWith("127.") || h.equals("::1") || h.equals("[::1]") || h.equals("0.0.0.0");
    }
}
