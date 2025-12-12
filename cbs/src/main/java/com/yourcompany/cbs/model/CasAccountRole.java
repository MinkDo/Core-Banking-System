package com.yourcompany.cbs.model;

import java.io.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import com.yourcompany.cbs.Enums.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_CASACCTROLE")
@IdClass(CasAccountRole.CasAccountRoleId.class)
public class CasAccountRole {
    
    @Id
    @Column(name = "CASGUID", length = 100)
    @Hidden
    private String casGuid;
    
    @Id
    @Column(name = "ROLE", length = 100)
    @Required
    private String role;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CASGUID", insertable = false, updatable = false)
    @DescriptionsList(descriptionProperties = "code, title")
    @ReadOnly
    private AccountingScheme accountingScheme;
    
    @Column(name = "NOTES", length = 4000)
    private String notes;
    
    @Column(name = "ISOWN")
    @Hidden
    private Integer isOwn;
    
    @Column(name = "REGROLE", length = 100)
    @Enumerated(EnumType.STRING)
    private RegRoleType regRole;
    
    @Column(name = "REGSECTION", length = 100)
    @Hidden
    private String regSection;
    
    @Column(name = "POSTINGFUSIONSCHEMEGUID", length = 100)
    @Hidden
    private String postingFusionSchemeGuid;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ACCTPLANITEMGUID", referencedColumnName = "GUID")
    @ReferenceView("Simple")
    @DescriptionsList(
        descriptionProperties = "code, title",
        condition = "${code} is not null"
    )
    @NoCreate @NoModify
    private ChartOfAccount chartOfAccount;
    
    @Column(name = "CORRESPINCACCTROLE", length = 100)
    @Hidden
    private String correspIncAcctRole;
    
    @Column(name = "INCCATEGORYCODE", length = 100)
    @Hidden
    private String incCategoryCode;
    
    @Column(name = "INCCATEGORYTEXT", length = 4000)
    @Hidden
    private String incCategoryText;
    
    @Column(name = "SEQ")
    @ReadOnly
    private Integer seq;
    
    @Column(name = "RESIDENCY")
    @Hidden
    private Integer residency;
    
    @Column(name = "SUBJECTTYPEID")
    @Hidden
    private Integer subjectTypeId;
    
    @Column(name = "MAXTERMMONTH")
    @Hidden
    private Integer maxTermMonth;
    
    @Column(name = "MAXTERMDAY")
    @Hidden
    private Integer maxTermDay;
    
    @Column(name = "MAINCCY")
    @Hidden
    private Integer mainCcy;
    
    @Column(name = "CLASSIFIERS", length = 1000)
    @Hidden
    private String classifiers;
    
    @Column(name = "ACCTMAPGUID", length = 100)
    @Hidden
    private String acctMapGuid;
    
    @Column(name = "ISACTIVE")
    @ReadOnly
    private Integer isActive;
    
    @PrePersist
    private void setDefaultValues() {
        // CRITICAL: Set casGuid from parent AccountingScheme
        if (casGuid == null && accountingScheme != null) {
            casGuid = accountingScheme.getGuid();
        }
        
        // Calculate seq (auto increment)
        if (seq == null && accountingScheme != null) {
            Integer maxSeq = accountingScheme.getAccountRoleList().stream()
                .map(CasAccountRole::getSeq)
                .filter(s -> s != null)
                .max(Integer::compareTo)
                .orElse(0);
            seq = maxSeq + 1;
        } else if (seq == null) {
            seq = 1;
        }
        
        // Set required NOT NULL fields
        if (role == null) {
            role = "Current Account";
        }
        
        if (regRole == null) {
            regRole = RegRoleType.CURRENT;
        }
        
        if (isOwn == null) {
            isOwn = 1;
        }
        
        if (isActive == null) {
            isActive = 1;
        }
    }
    
    @Override
    public String toString() {
        return role != null ? role : "<no role>";
    }
    
    // Composite Key Class
    @Getter @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class CasAccountRoleId implements Serializable {
        private static final long serialVersionUID = 1L;
        private String casGuid;
        private String role;
    }
}