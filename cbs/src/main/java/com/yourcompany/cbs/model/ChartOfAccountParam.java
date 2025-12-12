//package com.yourcompany.cbs.model;
//
//import java.time.*;
//
//import javax.persistence.*;
//
//import org.openxava.annotations.*;
//
//import lombok.*;
//
//@Entity
//@Getter @Setter
//// ⚙️ Nếu bạn đọc trực tiếp từ VIEW thì:
////@Table(name = "VW_CHARTOFACCTPARAM")
//// Hoặc nếu đọc từ bảng thật:
// @Table(name = "SHADOW_ACCOUNTPLANITEMPARAM")
//public class ChartOfAccountParam {
//
//    @Id
//    @Hidden
//    @Column(name = "GUID")
//    private String id;
//
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "ACCOUNTPRANITEMGUID")
//    private ChartOfAccount chartOfAccount;
//
//    @Column(name = "PARAMNAME", length = 100)
//    private String paramName;
//
//    @Column(name = "PARAMVALUE", length = 200)
//    private String paramValue;
//
//    @Column(name = "LASTUPDATETIME")
//    private LocalDateTime lastUpdateTime;
//}
