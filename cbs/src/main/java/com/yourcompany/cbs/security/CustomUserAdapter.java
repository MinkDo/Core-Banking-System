package com.yourcompany.cbs.security;

import java.util.*;

import javax.persistence.*;

import org.mindrot.jbcrypt.*;
import org.openxava.jpa.*;

import com.yourcompany.cbs.model.*;

/**
 * Adapter để integrate CBS User với Naviox
 */
public class CustomUserAdapter {
    
    /**
     * Authenticate user
     */
    public static boolean authenticate(String username, String password) {
        EntityManager em = null;
        
        try {
            em = XPersistence.getManager();
            
            // Find user
            User user = em.find(User.class, username);
            
            if (user == null || !user.getActive()) {
                return false;
            }
            
            // Verify password with BCrypt
            boolean authenticated = BCrypt.checkpw(password, user.getPassword());
            
            if (authenticated) {
                // ✅ KHÔNG tự tạo transaction - dùng transaction của OpenXava
                // Update last login trong transaction riêng sau này
                try {
                    // Tạo EntityManager mới cho update
                    EntityManager updateEm = XPersistence.createManager();
                    EntityTransaction tx = updateEm.getTransaction();
                    tx.begin();
                    
                    User updateUser = updateEm.find(User.class, username);
                    if (updateUser != null) {
                        updateUser.setLastLoginDate(new Date());
                        updateEm.merge(updateUser);
                    }
                    
                    tx.commit();
                    updateEm.close();
                } catch (Exception e) {
                    // Nếu update last login fail, vẫn cho login
                    e.printStackTrace();
                }
                
                return true;
            }
            
            return false;
            
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            // ❌ KHÔNG close EntityManager - OpenXava sẽ tự close
            // if (em != null) {
            //     em.close();
            // }
        }
    }
    
    /**
     * Get user roles
     */
    public static List<String> getUserRoles(String username) {
        EntityManager em = null;
        
        try {
            em = XPersistence.getManager();
            User user = em.find(User.class, username);
            
            if (user == null) {
                return new ArrayList<>();
            }
            
            List<String> roles = new ArrayList<>();
            for (Role role : user.getRoles()) {
                roles.add(role.getName());
            }
            
            return roles;
            
        } catch (Exception e) {
            return new ArrayList<>();
        }
        // ❌ KHÔNG close EntityManager
    }
    
    /**
     * Check if user has role
     */
    public static boolean hasRole(String username, String roleName) {
        List<String> roles = getUserRoles(username);
        return roles.stream()
                .anyMatch(r -> r.equalsIgnoreCase(roleName));
    }
    
    /**
     * Get current user from database
     */
    public static User getUser(String username) {
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        
        EntityManager em = null;
        try {
            em = XPersistence.getManager();
            return em.find(User.class, username);
        } catch (Exception e) {
            return null;
        }
        // ❌ KHÔNG close EntityManager
    }
    
    /**
     * Create new user
     */
    public static boolean createUser(String username, String password, String fullName, String email) {
        EntityManager em = null;
        EntityTransaction tx = null;
        
        try {
            // ✅ Tạo EntityManager riêng cho create user
            em = XPersistence.createManager();
            tx = em.getTransaction();
            tx.begin();
            
            // Check if username exists
            Long count = (Long) em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = :username"
            )
            .setParameter("username", username)
            .getSingleResult();
            
            if (count > 0) {
                tx.rollback();
                return false;
            }
            
            // Create user
            User user = new User();
            user.setUsername(username);
            user.setPassword(BCrypt.hashpw(password, BCrypt.gensalt(12)));
            user.setFullName(fullName);
            user.setEmail(email);
            user.setActive(true);
            user.setCreatedDate(new Date());
            
            // Assign default USER role
            Role userRole = (Role) em.createQuery(
                "SELECT r FROM Role r WHERE r.name = 'USER'"
            ).getSingleResult();
            
            if (userRole != null) {
                user.getRoles().add(userRole);
            }
            
            em.persist(user);
            tx.commit();
            
            return true;
            
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            e.printStackTrace();
            return false;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }
}