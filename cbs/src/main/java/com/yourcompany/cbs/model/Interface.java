package com.yourcompany.cbs.model;

import java.time.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_INTERFACE")
@Tab(
    name = "Default",
    properties = "id, title, ownerInstId, retryCount, retryPeriod, considerRetryCountForSms, highPerformanceRetries, retryThreadCnt, cancelDelay, regErrorTranOnRepeatFailure, doNotUseAnotherAadcChannels, uploadStipDelay, logMessage, arteTraceProfile, lastUpdateTime, lastUpdateUsername",
    defaultOrder = "id",
    baseCondition = "classGuid = 'aclDLSUAOUUB5C7VKYO3QRJDJY36U'"
)
@View(name = "Main",
    members =
    "General {" +
        "id; " +
        "rid; " +
        "classGuid; " +
        "title; " +
        "ownerInstId; " +
        "retryCount; " +
        "retryPeriod; " +
        "considerRetryCountForSms; " +
        "highPerformanceRetries; " +
        "retryThreadCnt; " +
        "cancelDelay; " +
        "regErrorTranOnRepeatFailure; " +
        "doNotUseAnotherAadcChannels; " +
        "uploadStipDelay; " +
        "logMessage; " +
        "arteTraceProfile; " +
        "notes; " +
        "lastUpdateTime; " +
        "lastUpdateUsername; " +
    "}"
)
public class Interface {

    @Id
    @Column(name = "ID")
    private String id;

    @Column(name = "RID")
    private String rid;

    @Column(name = "CLASSGUID")
    private String classGuid;

    @Column(name = "TITLE")
    @Required
    private String title;

    @Column(name = "OWNERINSTID")
    private String ownerInstId;

    @Column(name = "RETRYCOUNT")
    private Integer retryCount;

    @Column(name = "RETRYPERIOD")
    private Integer retryPeriod;

    @Column(name = "CONSIDERRETRYCOUNTFORSMS")
    private Boolean considerRetryCountForSms;

    @Column(name = "HIGHPERFORMANCERETRIES")
    private Boolean highPerformanceRetries;

    @Column(name = "RETRYTHREADCNT")
    private Integer retryThreadCnt;

    @Column(name = "CANCELDELAY")
    private Integer cancelDelay;

    @Column(name = "REGERRORTRANONREPEATFAILURE")
    private Boolean regErrorTranOnRepeatFailure;

    @Column(name = "DONOTUSEANOTHERAADCCHANNELS")
    private Boolean doNotUseAnotherAadcChannels;

    @Column(name = "UPLOADSTIPDELAY")
    private Integer uploadStipDelay;

    @Column(name = "LOGMESSAGE")
    private Boolean logMessage;

    @Column(name = "ARTETRACEPROFILE")
    private String arteTraceProfile;

    @Column(name = "NOTES", length = 2000)
    @Stereotype("MEMO")
    private String notes;

    @Column(name = "LASTUPDATETIME")
    private LocalDateTime lastUpdateTime;

    @Column(name = "LASTUPDATEUSERNAME")
    private String lastUpdateUsername;

    // 🔹 Field ảo hiển thị tên thân thiện của Interface Class
    @Transient
    @ReadOnly
    @Depends("classGuid")
    public String getInterfaceClassName() {
        if ("aclDLSUAOUUB5C7VKYO3QRJDJY36U".equals(classGuid)) {
            return "TCI Outgoing Interface";
        }
        return classGuid;
    }

    @Override
    public String toString() {
        return id + ") " + title;
    }
}
