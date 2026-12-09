package com.bridgelabz.labone.filter;

import com.bridgelabz.labone.config.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class HttpRequestContextFilter extends OncePerRequestFilter {

    private final RequestContext requestContext;

    public HttpRequestContextFilter(RequestContext requestContext) {
        this.requestContext = requestContext;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        requestContext.setRequestId(UUID.randomUUID().toString());
        requestContext.setIpAddress(request.getRemoteAddr());
        filterChain.doFilter(request, response);
    }
}
