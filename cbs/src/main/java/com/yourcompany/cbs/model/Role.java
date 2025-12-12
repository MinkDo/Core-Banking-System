package com.yourcompany.cbs.model;

import java.security.*;
import java.util.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "CBS_ROLE")
@View(members = "name; description; permissions")
@Tab(properties = "name, description")
public class Role {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ROLE_ID")
    @Hidden
    private Long roleId;
    
    @Column(name = "NAME", length = 50, unique = true, nullable = false)
    @Required
    private String name;
    
    @Column(name = "DESCRIPTION", length = 200)
    @Stereotype("MEMO")
    private String description;
    
    @ManyToMany
    @JoinTable(
        name = "CBS_ROLE_PERMISSION",
        joinColumns = @JoinColumn(name = "ROLE_ID"),
        inverseJoinColumns = @JoinColumn(name = "PERMISSION_ID")
    )
    @ListProperties("moduleName, accessLevel")
    private Collection<Permission> permissions = new ArrayList<>();
    
    @Override
    public String toString() {
        return name;
    }
}