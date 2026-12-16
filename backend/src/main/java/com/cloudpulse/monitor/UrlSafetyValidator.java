package com.cloudpulse.monitor;

import com.cloudpulse.common.ApiException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;

/**
 * Rejects URLs that are not http/https or that point to private or internal addresses.
 * This stops users from making our server probe its own network (SSRF).
 * The worker must check again right before each request (Phase 8), because DNS can change.
 */
@Component
public class UrlSafetyValidator {

    private static final String INVALID = "must be a valid http or https URL";
    private static final String INTERNAL = "must not point to a private or internal address";

    public void validate(String rawUrl) {
        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (URISyntaxException e) {
            throw ApiException.badRequest("url", INVALID);
        }

        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw ApiException.badRequest("url", INVALID);
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw ApiException.badRequest("url", INVALID);
        }
        if (host.equalsIgnoreCase("localhost") || host.toLowerCase().endsWith(".localhost")) {
            throw ApiException.badRequest("url", INTERNAL);
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            return; // a site that does not resolve yet is allowed; the worker re-checks later
        }
        for (InetAddress address : addresses) {
            if (isInternal(address)) {
                throw ApiException.badRequest("url", INTERNAL);
            }
        }
    }

    static boolean isInternal(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) {
            return true;
        }
        byte[] b = a.getAddress();
        if (b.length == 4) {
            int first = b[0] & 0xFF;
            int second = b[1] & 0xFF;
            return first == 0 || (first == 100 && second >= 64 && second <= 127); // 100.64.0.0/10
        }
        if (b.length == 16) {
            return (b[0] & 0xFE) == 0xFC; // fc00::/7 unique local addresses
        }
        return false;
    }
}
