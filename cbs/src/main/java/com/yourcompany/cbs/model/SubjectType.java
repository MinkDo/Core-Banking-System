package com.yourcompany.cbs.model;

import java.math.*;
import java.util.*;

import javax.persistence.*;

import org.openxava.annotations.*;
import org.openxava.jpa.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_SUBJECTTYPE")
@Views({
    @View(name="Main",
        members=
            "General { " +
                "title; classGuid; parent; institution; " +
                "isActive; isCreationEnabled; operListGuid; ridGeneratorGuid; " +
                "rid; notes; " +
            "} " +
            "Advanced { " +
                "mainDocTypeId; dfltProfileId; tranViewSchemeId; " +
                "checkChildDocUniqueness; " +
                "unwantedSubjWarnScore; unwantedSubjWeakScore; unwantedSubjForbidScore; " +
                "unwantedSubjOvercomeRoles; " +
            "} " +
            "CLOB_Fields { " +
                "permittedDocTypes; permittedAttachmentTypes; permittedAddressTypes; " +
                "unwantedSubjRegs; revokedDocRegs; userAttrsDesc; autoCreatedContractTypes; " +
            "} " +
            "Presentations { " +
                "createPresentationGuid; managePresentationGuid; operatePresentationGuid; " +
            "} " +
            "Audit { " +
                "lastUpdateTime; lastUpdateUsername; " +
            "} " +
            "Children { children }"
    ),
    @View(name="ParentOnly", members="title"),
    @View(name="Create", 
        members="title; classGuid; parent; institution; " +
                "isActive; isCreationEnabled; " +
                "notes;")
})
@Tabs({
    @Tab(
        name = "Default",
        properties = "id, title, classGuid, parent.title, institution.name, rid, isActive, lastUpdateTime",
        defaultOrder = "${id} desc"
    )
})
public class SubjectType {
    
    // ========== NOT NULL FIELDS ==========
    
    @Id
    @Hidden
    @Column(name = "ID", nullable = false, precision = 9, scale = 0)
    private Long id;
    
    @Column(name = "EXTGUID", nullable = false, length = 100)
    @Hidden  // ✅ Ẩn và không có @Required vì sẽ auto-generate
    private String extGuid;
    
    @Column(name = "CLASSGUID", nullable = false, length = 100)
    @Enumerated(EnumType.STRING)
    @Required
    private ClassGuidType classGuid;
    
    @Column(name = "TITLE", nullable = false, length = 200)
    @Required
    private String title;
    
    @Column(name = "ISACTIVE", nullable = false, precision = 1, scale = 0)
    @Stereotype("BOOLEAN")
    private Boolean isActive;  // ✅ Bỏ @Required vì có default value
    
    @Column(name = "ISCREATIONENABLED", nullable = false, precision = 1, scale = 0)
    @Stereotype("BOOLEAN")
    private Boolean isCreationEnabled;  // ✅ Bỏ @Required vì có default value
    
    @Column(name = "LASTUPDATETIME", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    @Hidden  // ✅ Ẩn và không có @Required vì sẽ auto-generate
    private Date lastUpdateTime;
    
    // ========== NULLABLE FIELDS ==========
    
    @Column(name = "RID", length = 100)
    @ReadOnly
    private String rid;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "INSTID")
    @DescriptionsList(descriptionProperties = "name")
    private Institution institution;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "PARENTID")
    @DescriptionsList(descriptionProperties = "title")
    @ReferenceView("ParentOnly")
    private SubjectType parent;
    
    @Column(name = "OPERLISTGUID", length = 100)
    private String operListGuid;
    
    @Column(name = "MAINDOCTYPEID", precision = 9, scale = 0)
    private Long mainDocTypeId;
    
    @Column(name = "DFLTPROFILEID", precision = 18, scale = 0)
    private Long dfltProfileId;
    
    @Column(name = "RIDGENERATORGUID", length = 100)
    private String ridGeneratorGuid;
    
    @Column(name = "UNWANTEDSUBJWARNSCORE", precision = 9, scale = 0)
    private Long unwantedSubjWarnScore;
    
    @Column(name = "UNWANTEDSUBJWEAKSCORE", precision = 9, scale = 0)
    private Long unwantedSubjWeakScore;
    
    @Column(name = "UNWANTEDSUBJFORBIDSCORE", precision = 9, scale = 0)
    private Long unwantedSubjForbidScore;
    
    @Column(name = "UNWANTEDSUBJOVERCOMEROLES", length = 4000)
    @Stereotype("MEMO")
    private String unwantedSubjOvercomeRoles;
    
    @Column(name = "CREATEPRESENTATIONGUID", length = 100)
    private String createPresentationGuid;
    
    @Column(name = "MANAGEPRESENTATIONGUID", length = 100)
    private String managePresentationGuid;
    
    @Column(name = "OPERATEPRESENTATIONGUID", length = 100)
    private String operatePresentationGuid;
    
    @Column(name = "TRANVIEWSCHEMEID", precision = 9, scale = 0)
    private Long tranViewSchemeId;
    
    @Column(name = "NOTES", length = 4000)
    @Stereotype("MEMO")
    private String notes;
    
    @Column(name = "LASTUPDATEUSERNAME", length = 250)
    @ReadOnly
    private String lastUpdateUsername;
    
    @Column(name = "CHECKCHILDDOCUNIQUENESS", precision = 1, scale = 0)
    @Stereotype("BOOLEAN")
    private Boolean checkChildDocUniqueness;
    
    // ========== CLOB FIELDS ==========
    
    @Lob
    @Column(name = "PERMITTEDDOCTYPES")
    @Stereotype("MEMO")
    private String permittedDocTypes;
    
    @Lob
    @Column(name = "PERMITTEDATTACHMENTTYPES")
    @Stereotype("MEMO")
    private String permittedAttachmentTypes;
    
    @Lob
    @Column(name = "PERMITTEDADDRESSTYPES")
    @Stereotype("MEMO")
    private String permittedAddressTypes;
    
    @Lob
    @Column(name = "UNWANTEDSUBJREGS")
    @Stereotype("MEMO")
    private String unwantedSubjRegs;
    
    @Lob
    @Column(name = "REVOKEDDOCREGS")
    @Stereotype("MEMO")
    private String revokedDocRegs;
    
    @Lob
    @Column(name = "USERATTRSDESC")
    @Stereotype("MEMO")
    private String userAttrsDesc;
    
    @Lob
    @Column(name = "AUTOCREATEDCONTRACTTYPES")
    @Stereotype("MEMO")
    private String autoCreatedContractTypes;
    
    // ========== RELATIONSHIP ==========
    
    @OneToMany(mappedBy = "parent", cascade = CascadeType.ALL, orphanRemoval = true)
    @ListProperties("title, classGuid, rid, isActive")
    private Collection<SubjectType> children = new ArrayList<>();
    
    // ========== LIFECYCLE CALLBACKS ==========
    
    /**
     * ✅ Generate tất cả required fields trước khi validate
     */
    @PrePersist
    public void generateRequiredFields() {
        // 1. Generate ID từ sequence nếu chưa có
        if (this.id == null) {
            try {
                EntityManager em = XPersistence.getManager();
                BigDecimal nextVal = (BigDecimal) em.createNativeQuery(
                    "SELECT SHADOW_SUBJECTTYPE_SEQ.NEXTVAL FROM DUAL"
                ).getSingleResult();
                
                this.id = nextVal.longValue();
                
            } catch (Exception e) {
                throw new RuntimeException("Cannot generate ID from sequence: " + e.getMessage(), e);
            }
        }
        
        // 2. Generate EXTGUID (REQUIRED - nullable=false)
        if (this.extGuid == null || this.extGuid.trim().isEmpty()) {
            this.extGuid = "ST-" + UUID.randomUUID().toString().toUpperCase();
        }
        
        // 3. Generate RID nếu chưa có
        if (this.rid == null || this.rid.trim().isEmpty()) {
            this.rid = String.format("ST%05d", this.id);
        }
        
        // 4. Set default values cho BOOLEAN fields (REQUIRED - nullable=false)
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.isCreationEnabled == null) {
            this.isCreationEnabled = true;
        }
        
        // 5. Set LASTUPDATETIME (REQUIRED - nullable=false)
        this.lastUpdateTime = new Date();
        
        // 6. Set LASTUPDATEUSERNAME
        try {
            this.lastUpdateUsername = org.openxava.util.Users.getCurrent();
        } catch (Exception e) {
            this.lastUpdateUsername = "system";
        }
    }
    
    /**
     * ✅ Update audit info khi update entity
     */
    @PreUpdate
    public void updateAuditInfo() {
        this.lastUpdateTime = new Date();
        
        try {
            this.lastUpdateUsername = org.openxava.util.Users.getCurrent();
        } catch (Exception e) {
            this.lastUpdateUsername = "system";
        }
    }
    
    // ========== ENUM ==========
    
    public enum ClassGuidType {
        aclM6MA5GIQQVCWRAXVTW7UKD4BBI("Individual"),
        aclKRXP52FIHFH3JOTEXZ77W3M4QE("Corporate"),
        aclOBC34CSJ3BCZ3NSG7U6W4NFQLU("Department");
        
        private final String label;
        
        ClassGuidType(String label) { 
            this.label = label; 
        }
        
        @Override 
        public String toString() { 
            return label; 
        }
    }
}