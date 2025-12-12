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
@Table(name = "SHADOW_ACCOUNT")
@Tabs({
    @Tab(name = "AccountList", properties = "number, status, ccy, chartOfAcct")
})
@Views({
    @View(name = "Complete",
        members =
            "general { " +
            "number; externalNumber; status; ccy; institution; branch; contractId; acctRole; classification; chartOfAcct; hasCurBalance; hasBalanceHist; openDay; openerUsername; notes; " +
            "} " +
            "currentBalances { " +
            "ccy; balance; creditHold; debitHold; ledgerBalance; availableBalance; lastBalancedDay; lastPostingSeq; postedOperDay; " +
            "} " +
            "balanceHistory { balanceHistory }"
    ),
    @View(name = "Create",
        members =
            "general { " +
            "   number; externalNumber; status; chartOfAcct; notes; " +
            "}"
    )
})
public class Account {

    @Id
    @Hidden
    @Column(name = "ID")
    private Long id;

    @Column(name = "NUMBER_", length = 50)
    private String number;

    @Column(name = "EXTNUMBER", length = 50)
    private String externalNumber;

    @Column(name = "STATUS")
    private String status;

    @Column(name = "CCY")
    private String ccy;

    @Column(name = "BALANCE")
    private Double balance;

    @Column(name = "CREDITHOLD")
    private Double creditHold;

    @Column(name = "DEBITHOLD")
    private Double debitHold;

    @Column(name = "LEGERBALANCE")
    private Double ledgerBalance;

    @Column(name = "AVAILABLEBALANCE")
    private Double availableBalance;

    @Column(name = "LASTBALANCEDDAY")
    private LocalDate lastBalancedDay;

    @Column(name = "LASTPOSTINGSEQ")
    private Long lastPostingSeq;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CONTRACTID", insertable = false, updatable = false)
    @ReadOnly
    private IndividualContract individualContract;
    
    @Formula("(SELECT MAX(p.operday) FROM SHADOW_POSTING p WHERE p.accountid = id)")
    @ReadOnly
    private LocalDate postedOperDay;

    @Column(name = "OPENDAY")
    private LocalDate openDay;

    @Column(name = "OPENERUSERNAME", length = 50)
    private String openerUsername;

    @Column(length = 2000)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "INSTID", nullable = false)
    @DescriptionsList(descriptionProperties = "name", order = "name")
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "BRANCHID")
    @DescriptionsList(descriptionProperties = "name", order = "name")
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PLANITEMGUID", nullable = false)
    @DescriptionsList(descriptionProperties = "code, title", order = "code")
    private ChartOfAccount chartOfAcct;

    @Column(name = "CONTRACTID")
    private String contractId;

    @Transient @ReadOnly
    private String acctRole;

    @Transient @ReadOnly
    private String classification;

    @Transient @ReadOnly
    private Boolean hasCurBalance;

    @Transient @ReadOnly
    private Boolean hasBalanceHist;

    @Column(name = "MAINTAINBALANCEHIST", nullable = false)
    private Integer maintainBalanceHist;

    @Column(name = "HASH", nullable = false)
    private Integer hash;

    @OneToMany(mappedBy = "account")
    @ListProperties("businessDay, openingBalance, creditTurnoverAmount, debitTurnoverAmount, closingBalance")
    @ReadOnly
    private java.util.Collection<BalanceHistory> balanceHistory;

    @Override
    public String toString() {
        return number != null ? number : "<no account>";
    }

    // 🔹 Gán giá trị tự động trước khi lưu
    @PrePersist
    public void prePersist() {
        // 1️⃣ Sinh ID Long ≤ 18 chữ số
        if (id == null) {
            id = Math.abs(new Random().nextLong() % 1_000_000_000_000_000_000L) + 1;
        }

        // 2️⃣ ChartOfAcct bắt buộc
        if (chartOfAcct == null) {
            throw new IllegalStateException("ChartOfAccount không được null");
        }

        // 3️⃣ Institution từ ChartOfAcct nếu chưa có
        if (institution == null) {
            this.institution = chartOfAcct.getInst();
        }

        // 4️⃣ Currency từ ChartOfAcctSetting
        if (ccy == null && chartOfAcct.getAccountSetting() != null) {
            this.ccy = chartOfAcct.getAccountSetting().getCcy();
        }

        // 5️⃣ Status mặc định
        if (status == null) status = "A";

        // 6️⃣ Open day
        if (openDay == null) openDay = LocalDate.now();

        // 7️⃣ Maintain balance flags
        if (hasCurBalance == null) hasCurBalance = chartOfAcct.getHasCurBalance();
        if (hasBalanceHist == null) hasBalanceHist = chartOfAcct.getHasBalanceHist();
        if (maintainBalanceHist == null) maintainBalanceHist = (hasBalanceHist ? 1 : 0);

        // 8️⃣ Hash <= 9 chữ số
        if (hash == null) hash = Math.toIntExact(id % 1_000_000_000L);
    }
}
