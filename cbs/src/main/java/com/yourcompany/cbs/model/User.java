package com.yourcompany.cbs.model;

import java.util.*;

import javax.persistence.*;

import org.mindrot.jbcrypt.*;
import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter  // ✅ Thêm ở class level
@Table(name = "CBS_USER")
@Views({
    @View(name = "Create", 
        members = "username; password; confirmPassword; fullName; email; active"),
    @View(name = "Main", 
        members = 
            "General {" +
                "username; fullName; email; active;" +
            "}" +
            "Roles {" +
                "roles;" +
            "}" +
            "Audit {" +
                "createdDate; lastLoginDate;" +
            "}"
    )
})
@Tab(
    name = "Default",
    properties = "username, fullName, email, active, createdDate",
    defaultOrder = "${createdDate} desc"
)
public class User {
    
    @Id
    @Column(name = "USERNAME", length = 50, nullable = false)
    @Required
    private String username;
    
    @Column(name = "PASSWORD", length = 100, nullable = false)
    @Required
    @Stereotype("PASSWORD")
    private String password;
    
    @Transient
    @Stereotype("PASSWORD")
    private String confirmPassword;
    
    @Column(name = "FULL_NAME", length = 200)
    @Required
    private String fullName;
    
    @Column(name = "EMAIL", length = 100)
    @Required
    @Stereotype("EMAIL")
    private String email;
    
    @Column(name = "ACTIVE")
    @DefaultValueCalculator(org.openxava.calculators.TrueCalculator.class)
    @Stereotype("BOOLEAN")
    private Boolean active;
    
    @Column(name = "CREATED_DATE")
    @Temporal(TemporalType.TIMESTAMP)
    @ReadOnly
    private Date createdDate;
    
    @Column(name = "LAST_LOGIN_DATE")
    @Temporal(TemporalType.TIMESTAMP)
    @ReadOnly
    private Date lastLoginDate;
    
    @ManyToMany
    @JoinTable(
        name = "CBS_USER_ROLE",
        joinColumns = @JoinColumn(name = "USERNAME"),
        inverseJoinColumns = @JoinColumn(name = "ROLE_ID")
    )
    @ListProperties("name, description")
    private Collection<Role> roles = new ArrayList<>();
    
    @PrePersist
    public void prePersist() {
        if (createdDate == null) {
            createdDate = new Date();
        }
        // Hash password before save using BCrypt
        if (password != null && !isPasswordHashed(password)) {
            password = BCrypt.hashpw(password, BCrypt.gensalt(12));
        }
    }
    
    /**
     * Check if password is already hashed (BCrypt hashes start with $2a$)
     */
    private boolean isPasswordHashed(String password) {
        return password != null && password.startsWith("$2a$");
    }
    
    /**
     * Verify password against stored hash
     */
    public boolean verifyPassword(String plainPassword) {
        if (plainPassword == null || this.password == null) {
            return false;
        }
        return BCrypt.checkpw(plainPassword, this.password);
    }
    
    @Override
    public String toString() {
        return username + " - " + fullName;
    }
}