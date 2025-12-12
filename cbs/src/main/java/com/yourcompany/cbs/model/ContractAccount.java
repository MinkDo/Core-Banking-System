package com.yourcompany.cbs.model;

import javax.persistence.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_CONTRACTACCT")
public class ContractAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Column(name = "CONTRACTID")
    private String contractId;

    @Column(name = "ACCTID")
    private String accountId;

    @Column(name = "ACCTROLE", length = 50)
    private String acctRole;

    @Column(name = "CLASSIFICATION", length = 50)
    private String classification;
}
