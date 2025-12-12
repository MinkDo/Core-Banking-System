package com.yourcompany.cbs.servlets;

import java.io.*;
import java.util.*;

import javax.persistence.*;
import javax.servlet.*;
import javax.servlet.annotation.*;
import javax.servlet.http.*;

import org.mindrot.jbcrypt.*;
import org.openxava.jpa.*;

import com.yourcompany.cbs.model.*;

@WebServlet("/RegisterServlet")
public class RegisterServlet extends HttpServlet {
    
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        // Get form parameters
        String username = request.getParameter("username");
        String password = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");
        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        
        // Validate input
        if (username == null || username.trim().isEmpty() ||
            password == null || password.trim().isEmpty() ||
            fullName == null || fullName.trim().isEmpty() ||
            email == null || email.trim().isEmpty()) {
            
            response.sendRedirect("register.jsp?error=true&message=All fields are required");
            return;
        }
        
        // Validate password match
        if (!password.equals(confirmPassword)) {
            response.sendRedirect("register.jsp?error=true&message=Passwords do not match");
            return;
        }
        
        // Validate password length
        if (password.length() < 8) {
            response.sendRedirect("register.jsp?error=true&message=Password must be at least 8 characters");
            return;
        }
        
        EntityManager em = null;
        EntityTransaction tx = null;
        
        try {
            em = XPersistence.getManager();
            tx = em.getTransaction();
            tx.begin();
            
            // Check if username already exists
            Long count = (Long) em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = :username"
            )
            .setParameter("username", username)
            .getSingleResult();
            
            if (count > 0) {
                tx.rollback();
                response.sendRedirect("register.jsp?error=true&message=Username already exists");
                return;
            }
            
            // Check if email already exists
            count = (Long) em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.email = :email"
            )
            .setParameter("email", email)
            .getSingleResult();
            
            if (count > 0) {
                tx.rollback();
                response.sendRedirect("register.jsp?error=true&message=Email already registered");
                return;
            }
            
            // Create new user
            User user = new User();
            user.setUsername(username);
            user.setPassword(BCrypt.hashpw(password, BCrypt.gensalt(12)));
            user.setFullName(fullName);
            user.setEmail(email);
            user.setActive(true);
            user.setCreatedDate(new Date());
            
            // Assign default "USER" role
            Role userRole = (Role) em.createQuery(
                "SELECT r FROM Role r WHERE r.name = :name"
            )
            .setParameter("name", "USER")
            .getSingleResult();
            
            if (userRole != null) {
                user.getRoles().add(userRole);
            }
            
            em.persist(user);
            tx.commit();
            
            // Registration successful - redirect to login
            response.sendRedirect("login.jsp?registered=true");
            
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            e.printStackTrace();
            response.sendRedirect("register.jsp?error=true&message=Registration failed: " + e.getMessage());
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }
    
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        response.sendRedirect("register.jsp");
    }
}