package com.yourcompany.cbs.model;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;


@Entity
@Getter @Setter
@Table(name = "SHADOW_ISO8583INTERFACEUNIT")
@Tab(properties="ininterface, outinterface, autologon, inreqcnt, outreqcnt, extportisserver, extportaddress, extportframe")
@View(name="Simple",
members=
    "ininterface; outinterface; autologon; inreqcnt; outreqcnt; " +
    "extportisserver; extportaddress; extportframe"
)
public class Iso8583InterfaceUnit {

    @Id
    @Column(name = "ID")
    private Long id;  // NUMBER(9,0) → Long

    @Column(name = "ININTERFACE")
    private Long ininterface;

    @Column(name = "OUTINTERFACE")
    private Long outinterface;

    @Column(name = "AUTOLOGON")
    private Boolean autologon;

    @Column(name = "INREQCNT")
    private Integer inreqcnt;

    @Column(name = "OUTREQCNT")
    private Integer outreqcnt;

    @Column(name = "CONNECTED")
    private Boolean connected;

    @Column(name = "LOGGEDON")
    private Boolean loggedOn;

    @Column(name = "EXTPORTISSERVER")
    private Boolean extportisserver;

    @Column(name = "EXTPORTADDRESS")
    private String extportaddress;

    @Column(name = "EXTPORTFRAME")
    private String extportframe;

    @Override
    public String toString() {
        return "Connected: " + (connected != null && connected ? "Yes" : "No") +
               ", LoggedOn: " + (loggedOn != null && loggedOn ? "Yes" : "No");
    }
}
