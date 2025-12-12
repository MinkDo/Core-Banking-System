package com.yourcompany.cbs.model;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_RDX_UNIT")
@Tab(
    name = "Default",
    properties = "id, status, unitClassName, title, use",
    defaultOrder = "id",
    baseCondition = "classGuid = 'aclXEJO25N6EFFGFPBCZQGZMCBLRQ'"
   
)
@View(name = "Main",

    members =
    "General {" +
        "id; rid; classGuid; title; use; status; " +

    "} " +
    "Settings {" +
        "ininterface; outinterface; autologon; inreqcnt; outreqcnt; " +
    "} " +
    "ExternalPort {" +
        "extportisserver; extportaddress; extportframe; " +
    "}"
)
public class RdxUnit {

    @Id
    @Column(name = "ID")
    private Long id;  // NUMBER(9,0) → Long

    @Column(name = "RID")
    private String rid;

    @Column(name = "CLASSGUID")
    private String classGuid;

    @Column(name = "TITLE")
    @Required
    private String title;

    @Column(name = "\"USE\"")
    private Boolean use; // NUMBER(1,0) → Boolean

    @Column(name = "STARTED")
    private Boolean started;

    @Column(name = "POSTPONED")
    private Boolean postponed;

    @OneToOne
    @JoinColumn(name = "ID", referencedColumnName = "ID")
    @ReferenceView("Simple")
    private Iso8583InterfaceUnit isoUnit;

    /* =======================================================
       🔹 Getter/Setter trung gian cho nhóm Settings
       ======================================================= */

    public Long getIninterface() {
        return isoUnit != null ? isoUnit.getIninterface() : null;
    }

    public void setIninterface(Long ininterface) {
        if (isoUnit != null) isoUnit.setIninterface(ininterface);
    }

    public Long getOutinterface() {
        return isoUnit != null ? isoUnit.getOutinterface() : null;
    }

    public void setOutinterface(Long outinterface) {
        if (isoUnit != null) isoUnit.setOutinterface(outinterface);
    }

    public Boolean getAutologon() {
        return isoUnit != null ? isoUnit.getAutologon() : null;
    }

    public void setAutologon(Boolean autologon) {
        if (isoUnit != null) isoUnit.setAutologon(autologon);
    }

    public Integer getInreqcnt() {
        return isoUnit != null ? isoUnit.getInreqcnt() : null;
    }

    public void setInreqcnt(Integer inreqcnt) {
        if (isoUnit != null) isoUnit.setInreqcnt(inreqcnt);
    }

    public Integer getOutreqcnt() {
        return isoUnit != null ? isoUnit.getOutreqcnt() : null;
    }

    public void setOutreqcnt(Integer outreqcnt) {
        if (isoUnit != null) isoUnit.setOutreqcnt(outreqcnt);
    }

    /* =======================================================
       🔹 Getter/Setter trung gian cho nhóm ExternalPort
       ======================================================= */

    public Boolean getExtportisserver() {
        return isoUnit != null ? isoUnit.getExtportisserver() : null;
    }

    public void setExtportisserver(Boolean extportisserver) {
        if (isoUnit != null) isoUnit.setExtportisserver(extportisserver);
    }

    public String getExtportaddress() {
        return isoUnit != null ? isoUnit.getExtportaddress() : null;
    }

    public void setExtportaddress(String extportaddress) {
        if (isoUnit != null) isoUnit.setExtportaddress(extportaddress);
    }

    public String getExtportframe() {
        return isoUnit != null ? isoUnit.getExtportframe() : null;
    }

    public void setExtportframe(String extportframe) {
        if (isoUnit != null) isoUnit.setExtportframe(extportframe);
    }

    /* =======================================================
       🔹 Status và UnitClassName
       ======================================================= */

    @ReadOnly
    @Depends("started, postponed")
    public String getStatus() {
        if (Boolean.TRUE.equals(started)) {
            return Boolean.TRUE.equals(postponed) ? "Postponed" : "Running";
        }
        return Boolean.TRUE.equals(postponed) ? "Postponed" : "Stopped";
    }

    @Transient
    @ReadOnly
    @Depends("classGuid")
    public String getUnitClassName() {
        if ("aclXEJO25N6EFFGFPBCZQGZMCBLRQ".equals(classGuid)) {
            return "TCI Interface Unit";
        }
        return classGuid;
    }

    @Override
    public String toString() {
        return id + ") " + title;
    }
}
