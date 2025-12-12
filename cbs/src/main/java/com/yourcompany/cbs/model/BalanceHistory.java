package com.yourcompany.cbs.model;

import java.time.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "BALANCEHIST")
public class BalanceHistory {


    @Column(name = "DAY")
    @ReadOnly
    private LocalDate businessDay;

    @Id
    @Column(name = "ACCOUNTID")
    @ReadOnly
    private String accountId;

    @Column(name = "SODBALANCE")
    @ReadOnly
    private Double openingBalance;

    @Column(name = "SUMCREDIT")
    @ReadOnly
    private Double creditTurnoverAmount;

    @Column(name = "SUMDEBIT")
    @ReadOnly
    private Double debitTurnoverAmount;

    @Column(name = "EODBALANCE")
    @ReadOnly
    private Double closingBalance;

    // Liên kết với Account để hiển thị trong tab con
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ACCOUNTID", insertable = false, updatable = false)
    @DescriptionsList(descriptionProperties = "number, ccy, status")
    private Account account;
}
