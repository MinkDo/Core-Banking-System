package com.yourcompany.cbs.model;

import java.time.*;
import java.util.*;

import javax.persistence.*;

import org.openxava.annotations.*;
import org.openxava.jpa.*;
import org.openxava.util.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_ACCOUNTPLANITEM")
@Tab(name = "ChartOfAccountList",
    properties = "code, subcode, title, syntheticAcctNum, hasCurBalance, hasBalanceHist, notes, lastUpdateTime, lastUpdateUserName"
)
@View(name="Complete",
    members=
        "general { " +
        "   code; subcode; title; syntheticAcctNum; inst; parentChartOfAcct;" +
        "   kind; hasCurBalance; hasBalanceHist;" +
        "   notes; lastUpdateTime; lastUpdateUserName; id " +
        "} " +
        "accountSettings { accountSetting } " +
        "accounts { accounts }"
)
@View(name="Create",
    members=
        "general { " +
        "   code; subcode; title; syntheticAcctNum; inst; parentChartOfAcct;" +
        "   kind; hasCurBalance; hasBalanceHist;" +
        "   notes; " +
        "} " +
        "accounts { accounts; }"
)
public class ChartOfAccount {

    @Id
    @Hidden
    @Column(name = "GUID", length = 100)
    private String id;

    @Column(name = "EXTGUID", length = 100, nullable = false)
    private String extGuid;

    @Column(length = 10)
    @Required
    private String code;

    @Column(length = 10)
    private String subcode;

    @Column(length = 100)
    private String title;

    @Column(name = "SYNTHETICACCTNUMBER", length = 50)
    private String syntheticAcctNum;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "INSTID")
    @DescriptionsList(descriptionProperties = "name", order = "name")
    @NoCreate @NoModify
    private Institution inst;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "PARENTITEMGUID")
    @DescriptionsList(descriptionProperties = "code, title", order = "code")
    @NoCreate @NoModify
    private ChartOfAccount parentChartOfAcct;

    @Column(length = 255)
    private String notes;

    @Column(name = "KIND", length = 1)
    private String kind;

    @Column(name = "HASCURBALANCE", nullable = false)
    private Boolean hasCurBalance = true;

    @Column(name = "HASBALANCEHIST", nullable = false)
    private Boolean hasBalanceHist = true;

    @Column(name = "LASTUPDATETIME", nullable = false)
    private LocalDateTime lastUpdateTime = LocalDateTime.now();

    @Column(name = "LASTUPDATEUSERNAME", length = 50)
    private String lastUpdateUserName;

    // ✅ Quan hệ 1-1 với ChartOfAccountSetting (cùng GUID)
    @OneToOne(fetch = FetchType.LAZY)
    @PrimaryKeyJoinColumn
    @ReferenceView("AccountSettingsView")
    @NoCreate @NoModify
    private ChartOfAccountSetting accountSetting;

    @OneToMany(mappedBy = "chartOfAcct", fetch = FetchType.LAZY)
    @ListProperties("id, number, status, ccy")
    @ListAction("Account.createCustom")
    private Collection<Account> accounts;

    // === Lifecycle Hooks ===
    @PrePersist
    private void onCreate() {
        if (this.id == null || this.id.isEmpty()) {
            this.id = UUID.randomUUID().toString().toUpperCase();
        }

        if (this.extGuid == null || this.extGuid.isEmpty()) {
            this.extGuid = this.id;
        }

        if (this.hasCurBalance == null) this.hasCurBalance = true;
        if (this.hasBalanceHist == null) this.hasBalanceHist = true;

        updateAuditFields();
    }

    @PreUpdate
    private void onUpdate() {
        updateAuditFields();
    }

    private void updateAuditFields() {
        this.lastUpdateTime = LocalDateTime.now();
        this.lastUpdateUserName = Users.getCurrent();
    }

    @PostPersist @PostUpdate
    public void refreshAfterSave() {
        XPersistence.getManager().refresh(this);
    }

    @Override
    public String toString() {
        return title != null ? title : "<no title>";
    }
}
