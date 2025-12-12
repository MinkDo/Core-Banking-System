package com.yourcompany.cbs.actions;

import javax.persistence.*;

import org.openxava.actions.*;
import org.openxava.jpa.*;

import com.yourcompany.cbs.model.*;

public class SaveUserAction extends SaveAction {
    
    @Override
    public void execute() throws Exception {
        // Get password values
        String password = (String) getView().getValue("password");
        String confirmPassword = (String) getView().getValue("confirmPassword");
        String username = (String) getView().getValue("username");
        
        // Validation for new user
        if (getView().isKeyEditable()) { // New user
            // Validate password required
            if (password == null || password.trim().isEmpty()) {
                addError("Password is required");
                return;
            }
            
            // Validate password match
            if (!password.equals(confirmPassword)) {
                addError("Passwords do not match");
                return;
            }
            
            // Validate password length
            if (password.length() < 8) {
                addError("Password must be at least 8 characters");
                return;
            }
            
            // Check if username already exists
            if (usernameExists(username)) {
                addError("Username '" + username + "' already exists");
                return;
            }
            
        } else { // Editing existing user
            // If password field is not empty, validate it
            if (password != null && !password.trim().isEmpty()) {
                // Check if password is already hashed
                if (!password.startsWith("$2a$")) {
                    // Validate password match
                    if (!password.equals(confirmPassword)) {
                        addError("Passwords do not match");
                        return;
                    }
                    
                    // Validate password length
                    if (password.length() < 8) {
                        addError("Password must be at least 8 characters");
                        return;
                    }
                }
            } else {
                // If password is empty, keep the old password
                EntityManager em = XPersistence.getManager();
                User existingUser = em.find(User.class, username);
                if (existingUser != null) {
                    // Set old password back
                    getView().setValue("password", existingUser.getPassword());
                }
            }
        }
        
        // Save the user
        super.execute();
        
        // Success message
        addMessage("User '" + username + "' saved successfully");
    }
    
    /**
     * Check if username already exists
     */
    private boolean usernameExists(String username) {
        if (username == null || username.trim().isEmpty()) {
            return false;
        }
        
        try {
            EntityManager em = XPersistence.getManager();
            Long count = (Long) em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = :username"
            )
            .setParameter("username", username)
            .getSingleResult();
            
            return count > 0;
            
        } catch (Exception e) {
            return false;
        }
    }
}