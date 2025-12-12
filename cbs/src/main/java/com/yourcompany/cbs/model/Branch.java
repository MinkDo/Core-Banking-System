package com.yourcompany.cbs.model;

import java.math.*;
import java.time.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_BRANCH", schema = "C##MANHHT")
@Tab(properties = "code, name, title, status, kind")
@View(name = "Main",
    members =
        "id, code;" +
        "institution;" +
        "name, title;" +
        "status, kind;" +
        "parentBranchId, departmentId;" +
        "notes;" +
        "lastUpdateTime, lastUpdateUserName"
)
public class Branch {
    
    @Id
    @Column(name = "ID", precision = 18)
    @Hidden
    private BigDecimal id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "INSTID", referencedColumnName = "ID", nullable = false)
    @Required
    @DescriptionsList
    private Institution institution;
    
    @Column(name = "CODE", precision = 9)
    private BigDecimal code;
    
    @Column(name = "PARENTBRANCHID", precision = 18)
    private BigDecimal parentBranchId;
    
    @Column(name = "NAME", length = 30, nullable = false)
    @Required
    private String name;
    
    @Column(name = "TITLE", length = 200)
    private String title;
    
    @Column(name = "DEPARTMENTID", precision = 18)
    private BigDecimal departmentId;
    
    @Column(name = "STATUS", length = 100)
    @Enumerated(EnumType.STRING)
    private StatusEnum status;
    
    @Column(name = "KIND", length = 100)
    @Enumerated(EnumType.STRING)
    private KindEnum kind;
    
    @Column(name = "NOTES", length = 4000)
    @Stereotype("MEMO")
    private String notes;
    
    @Lob
    @Column(name = "USERATTRS")
    @Hidden
    private String userAttrs;
    
    @Column(name = "LASTUPDATETIME", nullable = false)
    @ReadOnly
    private LocalDateTime lastUpdateTime;
    
    @Column(name = "LASTUPDATEUSERNAME", length = 250)
    @ReadOnly
    private String lastUpdateUserName;
    
    public enum StatusEnum {
        Open, Closed
    }
    
    public enum KindEnum {
        Financial, Admin
    }
    
    @PrePersist
    public void prePersist() {
        if (kind == null) kind = KindEnum.Financial;
        if (status == null) status = StatusEnum.Open;
        lastUpdateTime = LocalDateTime.now();
        if (lastUpdateUserName == null) lastUpdateUserName = "system";
    }
    
    @PreUpdate
    public void preUpdate() {
        lastUpdateTime = LocalDateTime.now();
        if (lastUpdateUserName == null) lastUpdateUserName = "system";
    }
    
    @Override
    public String toString() {
        return name != null ? name : "<no name>";
    }
}