package com.yourcompany.cbs.model;

import java.math.*;
import java.time.*;
import java.util.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_INSTITUTION")
@Tab(name = "Default",
    properties = "id, name, title, baseCcy, curOperDay, nextOperDay")
@View(name = "Create",
    members =
        "name, title;" +
        "minOperDay, baseCcy, isLocal;" +
        "corporationId;" +
        "notes"
)
@View(name = "Main",
    members =
    "General {"+
        "id;" +
        "name, title;" +
        "minOperDay, curOperDay, nextOperDay;" +
        "baseCcy, isLocal;" +
        "lastUpdateTime, lastUpdateUsername;" +
        "notes;" +
        "}"+
        "Branches{branches}"
      )
public class Institution {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "SEQ_SHADOW_INSTITUTION_GEN")
    @SequenceGenerator(
        name = "SEQ_SHADOW_INSTITUTION_GEN",
        sequenceName = "SEQ_SHADOW_INSTITUTION",
        allocationSize = 1
    )
    @Column(name = "ID", nullable = false, precision = 18)
    private BigDecimal id;  // Đổi từ Long sang BigDecimal

    @Column(name = "NAME", length = 15, nullable = false)
    @Required
    private String name;

    @Column(name = "TITLE", length = 200)
    private String title;

    @Column(name = "BASECCY", nullable = false)
    @Required
    private Integer baseCcy;

    @Column(name = "MINOPERDAY", nullable = false)
    private LocalDate minOperDay;

    @Column(name = "CUROPERDAY")
    private LocalDate curOperDay;

    @Column(name = "NEXTOPERDAY")
    private LocalDate nextOperDay;

    @Column(name = "ISLOCAL")
    private Integer isLocal;

    @Column(name = "CORPORATIONID", precision = 18)
    private BigDecimal corporationId;  // Đổi từ Long sang BigDecimal

    @Column(name = "NOTES", length = 4000)
    @Stereotype("MEMO")
    private String notes;

    @Column(name = "LASTUPDATETIME", nullable = false)
    @ReadOnly
    private LocalDateTime lastUpdateTime;

    @Column(name = "LASTUPDATEUSERNAME", length = 250)
    @ReadOnly
    private String lastUpdateUsername;

    @Column(name = "CALCENTRYBASEAMT", nullable = false)
    private Integer calcEntryBaseAmt;

    @Column(name = "ICHGFEECALCMODE", nullable = false)
    private Character ichgFeeCalcMode;

    @Column(name = "AUTHHOLDDURATION", nullable = false)
    private Integer authHoldDuration;

    @Column(name = "DISPUTEHOLDDURATION", nullable = false)
    private Integer disputeHoldDuration;

    @Column(name = "AUTOTEMPLATESEXTCARD", nullable = false)
    private Integer autoTemplateExtCard;

    @Column(name = "MERCHANTIDSRC", nullable = false)
    private Character merchantIdSrc;

    @Column(name = "TERMOPERDAYVARIANT", nullable = false)
    private Integer termOperDayVariant;

    @Column(name = "USEACCMAPFORUNKNOWNBANKTERMINA", nullable = false)
    private Integer useAccMapForUnknownBankTerminal;

    @Column(name = "ICHGFEEACCOUNTING", nullable = false)
    private Character ichgFeeAccounting;

    @Column(name = "ICHGFEEACCOUNTINGMASTER", nullable = false)
    private Character ichgFeeAccountingMaster;

    @Column(name = "ICHGFEEACCOUNTINGTERMOWNER", nullable = false)
    private Character ichgFeeAccountingTermOwner;

    @Column(name = "ICHGFEEACCOUNTINGCUSTOMER", nullable = false)
    private Character ichgFeeAccountingCustomer;

    @Column(name = "ICHGFEEACCOUNTINGAGENT", nullable = false)
    private Character ichgFeeAccountingAgent;

    @Column(name = "TRANLINKSEARCH1DEPT", nullable = false)
    private Integer tranLinkSearch1Dept;

    @Column(name = "TRANLINKSEARCH2DEPT", nullable = false)
    private Integer tranLinkSearch2Dept;

    @Column(name = "TRANLINKSEARCH2DEPTFORDEEPLINK", nullable = false)
    private Integer tranLinkSearch2DeptForDeepLink;

    @Column(name = "SYSTEMID", nullable = false)
    private Integer systemId;

    @Column(name = "EXPLICITSHARDINGCARDHOLDER", nullable = false)
    private Integer explicitShardingCardHolder;

    @Column(name = "EXPLICITSHARDINGMERCHANT", nullable = false)
    private Integer explicitShardingMerchant;

    @Column(name = "EXPLICITSHARDINGTERMINAL", nullable = false)
    private Integer explicitShardingTerminal;

    @Column(name = "ATTACHFINCONTRACTS", nullable = false)
    private Integer attachFinContracts;

    @Column(name = "EXCLUDEMERCHSETTLECONTRACTS", nullable = false)
    private Integer excludeMerchSettleContracts;

    @Column(name = "GENERATEENTRIES", nullable = false)
    private Integer generateEntries;

    @OneToMany(mappedBy = "institution")
    @ListProperties("code, name, title, status, kind")
    private Collection<Branch> branches;

    @PrePersist
    public void prePersist() {
        LocalDate today = LocalDate.now();
        if (minOperDay == null) minOperDay = today;
        if (curOperDay == null) curOperDay = today;
        if (nextOperDay == null) nextOperDay = today.plusDays(1);

        if (baseCcy == null) baseCcy = 704;
        if (isLocal == null) isLocal = 1;
        if (calcEntryBaseAmt == null) calcEntryBaseAmt = 1;
        if (ichgFeeCalcMode == null) ichgFeeCalcMode = 'A';
        if (authHoldDuration == null) authHoldDuration = 31;
        if (disputeHoldDuration == null) disputeHoldDuration = 100;
        if (autoTemplateExtCard == null) autoTemplateExtCard = 0;
        if (merchantIdSrc == null) merchantIdSrc = 'M';
        if (termOperDayVariant == null) termOperDayVariant = 0;
        if (useAccMapForUnknownBankTerminal == null) useAccMapForUnknownBankTerminal = 0;
        if (ichgFeeAccounting == null) ichgFeeAccounting = 'Y';
        if (ichgFeeAccountingMaster == null) ichgFeeAccountingMaster = 'Y';
        if (ichgFeeAccountingTermOwner == null) ichgFeeAccountingTermOwner = 'Y';
        if (ichgFeeAccountingCustomer == null) ichgFeeAccountingCustomer = 'Y';
        if (ichgFeeAccountingAgent == null) ichgFeeAccountingAgent = 'Y';
        if (tranLinkSearch1Dept == null) tranLinkSearch1Dept = 0;
        if (tranLinkSearch2Dept == null) tranLinkSearch2Dept = 0;
        if (tranLinkSearch2DeptForDeepLink == null) tranLinkSearch2DeptForDeepLink = 0;
        if (systemId == null) systemId = 1;
        if (explicitShardingCardHolder == null) explicitShardingCardHolder = 0;
        if (explicitShardingMerchant == null) explicitShardingMerchant = 0;
        if (explicitShardingTerminal == null) explicitShardingTerminal = 0;
        if (attachFinContracts == null) attachFinContracts = 0;
        if (excludeMerchSettleContracts == null) excludeMerchSettleContracts = 0;
        if (generateEntries == null) generateEntries = 0;

        lastUpdateTime = LocalDateTime.now();
        if (lastUpdateUsername == null) lastUpdateUsername = "system";
    }

    @PreUpdate
    public void preUpdate() {
        lastUpdateTime = LocalDateTime.now();
        if (lastUpdateUsername == null) lastUpdateUsername = "system";
    }

    @Override
    public String toString() {
        return name != null ? name : "<no name>";
    }
}