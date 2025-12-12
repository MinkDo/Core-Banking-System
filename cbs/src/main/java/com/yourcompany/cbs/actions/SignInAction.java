package com.yourcompany.cbs.actions;

import javax.servlet.http.*;

import org.openxava.actions.*;
import org.openxava.util.*;

import com.yourcompany.cbs.security.*;

/**
 * Custom SignIn Action for CBS Banking
 */
public class SignInAction extends ViewBaseAction {
    
    @Override
    public void execute() throws Exception {
        // Get values from view
        String user = (String) getView().getValue("user");
        String password = (String) getView().getValue("password");
        
        // Validate input
        if (Is.emptyString(user) || Is.emptyString(password)) {
            addError("Username and password are required");
            return;
        }
        
        // Authenticate
        if (CustomUserAdapter.authenticate(user, password)) {
            // Set user in session
            HttpServletRequest request = getRequest();
            HttpSession session = request.getSession(true);
            session.setAttribute("xava.user", user);
            session.setAttribute("naviox.user", user);
            
            // Set roles
            session.setAttribute("xava.roles", CustomUserAdapter.getUserRoles(user));
            
            // ❌ Bỏ update last login - không cần thiết lắm
            // new Thread(() -> {
            //     try {
            //         CustomUserAdapter.updateLastLogin(user);
            //     } catch (Exception e) {
            //         e.printStackTrace();
            //     }
            // }).start();
            
            // Add success message
            addMessage("Welcome, " + user + "!");
            String contextPath = request.getContextPath();
            // Change to User module
            getRequest().setAttribute("xava.executeOnChange", 
            	    "window.top.location.href='" + contextPath + "/m/ChartOfAccount';");
            
        } else {
            addError("Invalid username or password");
        }
    }
}