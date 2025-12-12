package com.yourcompany.cbs.security;

import java.io.*;

import javax.servlet.*;
import javax.servlet.annotation.*;
import javax.servlet.http.*;

@WebFilter("/m/*")
public class XavaAuthFilter implements Filter {
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        
        // Get username from session
        HttpSession session = httpRequest.getSession(false);
        String username = null;
        
        if (session != null) {
            username = (String) session.getAttribute("xava.user");
        }
        
        String requestURI = httpRequest.getRequestURI();
        
        // Allow access to SignIn module without authentication
        if (requestURI.contains("/m/SignIn")) {
            // ✅ Nếu đã login rồi mà vào SignIn, redirect về home
            if (username != null && !username.trim().isEmpty()) {
                httpResponse.sendRedirect(httpRequest.getContextPath() + "/m/User");
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        
        // Check if user is logged in
        if (username == null || username.trim().isEmpty()) {
            // Not logged in - redirect to SignIn module
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/m/SignIn");
            return;
        }
        
        // User is logged in - proceed
        chain.doFilter(request, response);
    }
    
    @Override
    public void init(FilterConfig filterConfig) {}
    
    @Override
    public void destroy() {}
}