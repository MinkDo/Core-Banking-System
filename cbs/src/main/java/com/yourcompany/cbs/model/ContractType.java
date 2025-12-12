package com.yourcompany.cbs.model;

import java.time.*;
import java.util.*;

import javax.persistence.*;
import javax.persistence.Entity;
import javax.persistence.Table;

import org.hibernate.annotations.*;
import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_CONTRACTTYPE")
@Tab(
    name = "Default",
    properties = "id, title, instId, contractClassName, isAbstract, parent.id, startDay, finishDay, name",
    defaultOrder = "id",
    baseCondition = "CONTRACTCLASSGUID = 'acl56VNILML7HOBDPJEAAN7YHKUNI'"
)
@View(name = "Main",
    members =
    "General {" +
        "id; " +
        "title; " +
        "instId; " +
        "branchId; " +
        "contractClassName; " +
        "parent; " +
        "isAbstract; " +
        "startDay; " +
        "finishDay; " +
        "applicableSubjectTypes; " +
        "notes; " +
        "lastUpdateTime; " +
        "lastUpdateUsername; " +
    "} " +
    "Parameters {" +
        "accountingScheme; " +
        "contractCurrency; " +
        "useCustCcy; " +
        "useOrigAmtForRev; " +
        "useOrigAmtForDisp; " +
        "useAuthRateForPresentment; " +
        "exchangeRateGroup; " +
        "reversalRateVersion; " +
        "disputeRateVersion; " +
        "presentmentRateVersion; " +
        "extraCxHold; " +
    "} " +
    "Children { childTypes }"
)
public class ContractType {

    @Id
    @Column(name = "ID")
    private String id;

    @Column(name = "CONTRACTCLASSGUID")
    private String contractClassGuid;

    @Column(name = "RID")
    private String rid;

    @Column(name = "INSTID")
    private String instId;

    @Column(name = "BRANCHID")
    private String branchId;

    @ManyToOne
    @JoinColumn(name = "PARENTID")
    @DescriptionsList(descriptionProperties = "name")
    private ContractType parent;

    @Column(name = "TITLE")
    @Required
    private String title;

    @Column(name = "ISABSTRACT")
    private Boolean isAbstract;

    @Column(name = "STARTDAY")
    private LocalDate startDay;

    @Column(name = "FINISHDAY")
    private LocalDate finishDay;

    @Column(name = "APPLICABLESUBJECTTYPES", length = 2000)
    @Stereotype("MEMO")
    private String applicableSubjectTypes;

    @Column(name = "NOTES", length = 2000)
    @Stereotype("MEMO")
    private String notes;

    @Column(name = "LASTUPDATETIME")
    private LocalDateTime lastUpdateTime;

    @Column(name = "LASTUPDATEUSERNAME")
    private String lastUpdateUsername;

    // 🔹 Danh sách child types
    @OneToMany(mappedBy = "parent")
    @ListProperties("id, title, instId, branchId, startDay, finishDay, lastUpdateTime")
    private Collection<ContractType> childTypes;
    
    // 🔹 Quan hệ với ContractParameter (ẩn, chỉ để query)
    @OneToMany(mappedBy = "contractType", fetch = FetchType.LAZY)
    @org.openxava.annotations.ListProperties("")  // Trick: empty properties = hidden
    private Collection<ContractParameter> parameters;

    // 🔹 Accounting Scheme - Sử dụng @JoinFormula
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinFormula("(SELECT p.VAL FROM SHADOW_RDX_UPVALREF p WHERE p.OWNERPID = ID AND p.DEFID = 'pruVWDRGL7ML7PBDNRTAAN7YHKUNI')")
    @DescriptionsList(descriptionProperties = "code, title")
    @ReadOnly
    private AccountingScheme accountingScheme;

    // 🔹 Contract Currency - Calculated field
    @Transient
    @ReadOnly
    @Depends("parameters")
    public String getContractCurrency() {
        if (parameters == null) return null;
        return parameters.stream()
            .filter(p -> ContractParameter.DEFID_CURRENCY.equals(p.getDefId()))
            .map(ContractParameter::getVal)
            .findFirst()
            .orElse(null);
    }
    
    // 🔹 Exchange Rate Group - Calculated field
    @Transient
    @ReadOnly
    @Depends("parameters")
    public String getExchangeRateGroup() {
        if (parameters == null) return null;
        return parameters.stream()
            .filter(p -> ContractParameter.DEFID_EXCHANGERATE.equals(p.getDefId()))
            .map(ContractParameter::getVal)
            .findFirst()
            .orElse(null);
    }

    @Column(name = "USECUSTCCY")
    private Boolean useCustCcy;

    @Column(name = "USEORIGAMTFORREV")
    private Boolean useOrigAmtForRev;

    @Column(name = "USEORIGAMTFORDISP")
    private Boolean useOrigAmtForDisp;

    @Column(name = "USEAUTHRATEFORPRESENTMENT")
    private Boolean useAuthRateForPresentment;

    @Column(name = "REVERSALRATEVERSION")
    private String reversalRateVersion;

    @Column(name = "DISPUTERATEVERSION")
    private String disputeRateVersion;

    @Column(name = "PRESENTMENTRATEVERSION")
    private String presentmentRateVersion;

    @Column(name = "EXTRACXHOLD")
    private String extraCxHold;

    // 🔹 Field ảo: hiển thị "ID) TITLE"
    @Transient
    @ReadOnly
    @Depends("id, title")
    public String getName() {
        return id + ") " + title;
    }

    // 🔹 Field ảo hiển thị tên thân thiện của Contract Class
    @Transient
    @ReadOnly
    @Depends("contractClassGuid")
    public String getContractClassName() {
        if ("acl56VNILML7HOBDPJEAAN7YHKUNI".equals(contractClassGuid)) {
            return "Shadow Account Contract";
        }
        return contractClassGuid;
    }

    @Override
    public String toString() {
        return getName();
    }
}