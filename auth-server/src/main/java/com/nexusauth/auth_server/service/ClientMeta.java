package com.nexusauth.auth_server.service;

import jakarta.servlet.http.HttpServletRequest;

public record ClientMeta(String ip, String userAgent) {
    public static ClientMeta from(HttpServletRequest r) {
        String ua = r.getHeader("User-Agent");
        return new ClientMeta(r.getRemoteAddr(), ua == null ? null : ua.substring(0, Math.min(ua.length(), 255)));
    }
}
