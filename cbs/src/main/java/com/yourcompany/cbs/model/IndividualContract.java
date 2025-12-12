package com.yourcompany.cbs.model;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_CONTRACT")
@SecondaryTable(
    name = "SHADOW_SHADOWCONTRACT",
    pkJoinColumns = @PrimaryKeyJoinColumn(name = "ID")
)
@View(name = "Main",
    members =
        "General { " +
            "classGuidName;" +
            "id, rid, instId, branchId, typeId;" +
            "clientId;" +
            "title;" +
            "status;" +
            "notes;" +
        "};" +
        "Parameters { " +
            "mainCcy;" +
            "permOverdraft, tmpOverdraft, tmpOverdraftExpiration, minBalance;" +
        "};" +
        "Accounts { " +
            "accounts;" +
        "}"
)
@Tab(
    name = "Default",
    properties = "id, rid, instId, branchId, typeId, clientId, title, mainCcy, status, permOverdraft, tmpOverdraft, tmpOverdraftExpiration, minBalance",
    baseCondition = "classGuid = 'acl56VNILML7HOBDPJEAAN7YHKUNI'"
)
public class IndividualContract {
    
    @Column(name = "CLASSGUID", length = 29)
    private String classGuid;
    
    @ReadOnly
    @Hidden
    public String getClassGuidName() {
        return "Shadow Account Contract";
    }
    
    @Id
    @Column(name = "ID")
    private Long id;
    
    @Column(name = "RID", length = 100)
    private String rid;
    
    @Column(name = "INSTID")
    private Long instId;
    
    @Column(name = "BRANCHID")
    private Long branchId;
    
    @Column(name = "TYPEID")
    private Integer typeId;
    
    @Column(name = "CLIENTID")
    private Long clientId;
    
    @Column(name = "TITLE", length = 200)
    private String title;
    
    // Cột từ SHADOW_CONTRACT
    @Column(name = "MAINCCY", length = 3)
    private String mainCcy;
    
    @Column(name = "STATUS", length = 3)
    private String status;
    
    @Column(name = "NOTES", length = 4000)
    @Stereotype("TEXT")
    private String notes;
    
    // Fields từ SHADOW_SHADOWCONTRACT (secondary table)
    @Column(name = "PERMOVERDRAFT", table = "SHADOW_SHADOWCONTRACT")
    private Double permOverdraft;
    
    @Column(name = "TMPOVERDRAFT", table = "SHADOW_SHADOWCONTRACT")
    private Double tmpOverdraft;
    
    @Column(name = "TMPOVERDRAFTEXPIRATION", table = "SHADOW_SHADOWCONTRACT")
    @Temporal(TemporalType.TIMESTAMP)
    private java.util.Date tmpOverdraftExpiration;
    
    @Column(name = "MINBALANCE", table = "SHADOW_SHADOWCONTRACT")
    private Double minBalance;
    
    // Quan hệ với Account
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "CONTRACTID", referencedColumnName = "ID", insertable = false, updatable = false)
    @ListProperties("number, status, ccy, balance, chartOfAcct.code")
    @ReadOnly
    private java.util.Collection<Account> accounts;
}