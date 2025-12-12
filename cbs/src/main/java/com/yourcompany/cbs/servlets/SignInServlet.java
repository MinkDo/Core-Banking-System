package com.yourcompany.cbs.servlets;

import java.io.*;

import javax.servlet.*;
import javax.servlet.annotation.*;
import javax.servlet.http.*;

import org.openxava.util.*;

import com.yourcompany.cbs.security.*;

@WebServlet("/signin")
public class SignInServlet extends HttpServlet {
    
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        String user = request.getParameter("user");
        String password = request.getParameter("password");
        
        // Validate input
        if (Is.emptyString(user) || Is.emptyString(password)) {
            response.sendRedirect(request.getContextPath() + "/m/SignIn?error=required");
            return;
        }
        
        // Authenticate
        if (CustomUserAdapter.authenticate(user, password)) {
            // Set user in session
            HttpSession session = request.getSession(true);
            session.setAttribute("xava.user", user);
            session.setAttribute("naviox.user", user);
            
            // Set roles
            session.setAttribute("xava.roles", CustomUserAdapter.getUserRoles(user));
            
//            // Update last login trong background
//            new Thread(() -> {
//                try {
//                    CustomUserAdapter.updateLastLogin(user);
//                } catch (Exception e) {
//                    e.printStackTrace();
//                }
//            }).start();
            
            // ✅ Redirect về trang chủ
            response.sendRedirect(request.getContextPath() + "/m/User");
            
        } else {
            // Authentication failed
            response.sendRedirect(request.getContextPath() + "/m/SignIn?error=invalid");
        }
    }
}