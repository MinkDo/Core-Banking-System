package com.yourcompany.cbs.model;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "CBS_PERMISSION")
@View(members = "moduleName; accessLevel; description")
@Tab(
    name = "Default",
    properties = "permissionId, moduleName, accessLevel, description"
)
public class Permission {
    
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "perm_seq")
    @SequenceGenerator(name = "perm_seq", sequenceName = "CBS_PERMISSION_SEQ", allocationSize = 1)
    @Column(name = "PERMISSION_ID")
    @Hidden
    private Long permissionId;
    
    @Column(name = "MODULE_NAME", length = 100, nullable = false)
    @Required
    private String moduleName;
    
    @Column(name = "ACCESS_LEVEL", length = 20, nullable = false)
    @Enumerated(EnumType.STRING)
    @Required
    private AccessLevel accessLevel;
    
    @Column(name = "DESCRIPTION", length = 200)
    @Stereotype("MEMO")
    private String description;
    
    public enum AccessLevel {
        READ_ONLY,    // Chỉ xem
        READ_WRITE,   // Xem và sửa
        FULL_ACCESS   // Full quyền (xem, sửa, xóa, tạo mới)
    }
    
    @Override
    public String toString() {
        return moduleName + " - " + accessLevel;
    }
}