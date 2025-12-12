package com.yourcompany.cbs.model;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "VW_CHARTOFACCTSETTINGS")
@View(name="AccountSettingsView",
    members=
        "ccy, kind; " +
        "correspondence, official, rounding; " +
        "postingCloseStoreDays, postingOpenStoreDays"
)

public class ChartOfAccountSetting {

    @Id
    @Column(name = "GUID", length = 100)
    private String id;

    @Column(length = 10)
    private String ccy;

    @Column(length = 20)
    private String kind;

    @Column(name = "CORRESPONDENCE")
    @Stereotype("BOOLEAN")
    private Boolean correspondence;

    @Column(name = "OFFICIAL")
    @Stereotype("BOOLEAN")
    private Boolean official;

    @Column(name = "ROUNDING")
    @Stereotype("BOOLEAN")
    private Boolean rounding;

    @Column(name = "POSTINGCLOSESTOREDAYS")
    private Integer postingCloseStoreDays;

    @Column(name = "POSTINGOPENSTOREDAYS")
    private Integer postingOpenStoreDays;

    @Override
    public String toString() {
        return ccy != null ? ccy : "<no ccy>";
    }
}
