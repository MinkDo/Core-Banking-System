package com.yourcompany.cbs.actions;

import javax.servlet.http.*;

import org.openxava.actions.*;

/**
 * Sign out action
 */
public class SignOutAction extends BaseAction {
    
    @Override
    public void execute() throws Exception {
        HttpServletRequest request = getRequest();
        HttpSession session = request.getSession(false);
        
        // Clear session
        if (session != null) {
            session.removeAttribute("xava.user");
            session.removeAttribute("naviox.user");
            session.removeAttribute("xava.roles");
            session.invalidate();
        }
        
        // ✅ KHÔNG CẦN Users.setCurrent(null) - Session đã clear rồi
        
        // Add message
        addMessage("You have been signed out successfully");
    }
}