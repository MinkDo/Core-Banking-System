package com.yourcompany.cbs.model;

import java.util.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_TRAN")
@Tabs({
    @Tab(
        name = "Default",
        properties = "id, instId, kindDisplay, resultDisplay, regTime, duration, clerkName",
        rowStyles = {
            @RowStyle(style = "success-row", property = "resultDisplay", value = "Approved")
        },
        defaultOrder = "${regTime} desc"
    )
})
@Views({
    @View(
        members =

                "id, instId, kindDisplay, resultDisplay;" +
                "regTime, origTime, operDay;" +



                "isReversal, isPartial, isAdvice;" +


                "custCardPan, custCardEntryMode;" +


                "custAmt, custCcy;" +





                "requestDisplay;" 

    )
})
public class TransactionMonitor {
    
    // ========== PRIMARY FIELDS ==========
    
    @Id
    @Column(name = "ID", nullable = false, precision = 18, scale = 0)
    @ReadOnly
    private Long id;
    
    @Column(name = "INSTID", precision = 18, scale = 0)
    @ReadOnly
    private Long instId;
    
    @Column(name = "KIND", length = 100)
    @ReadOnly
    private String kind;
    
    @Column(name = "RESULT", length = 250)
    @ReadOnly
    private String result;
    
    // ✅ FIX: Dùng Date thay vì LocalDateTime, và thêm @Temporal
    @Column(name = "REGTIME")
    @Temporal(TemporalType.TIMESTAMP)
    @ReadOnly
    private Date regTime;
    
    @Column(name = "ORIGTIME")
    @Temporal(TemporalType.TIMESTAMP)
    @ReadOnly
    private Date origTime;
    
    @Column(name = "DURATION", precision = 9, scale = 0)
    @ReadOnly
    private Long duration;
    
    @Column(name = "CLERKNAME", length = 250)
    @ReadOnly
    private String clerkName;
    
    // ========== BATCH & OPERATION DAY ==========
    
    @Column(name = "BATCHID", precision = 18, scale = 0)
    @ReadOnly
    private Long batchId;
    
    // ✅ FIX: Dùng Date thay vì LocalDate, và thêm @Temporal
    @Column(name = "OPERDAY")
    @Temporal(TemporalType.DATE)
    @ReadOnly
    private Date operDay;
    
    @Column(name = "ORIGINATORDAY")
    @Temporal(TemporalType.DATE)
    @ReadOnly
    private Date originatorDay;
    
    // ========== TRANSACTION STATE ==========
    
    @Column(name = "UNDOSTATE", length = 10)
    @ReadOnly
    private String undoState;
    
    @Column(name = "REJECTSTATE", length = 12)
    @ReadOnly
    private String rejectState;
    
    @Column(name = "LIFEPHASE", length = 50)
    @ReadOnly
    private String lifephase;
    
    @Column(name = "ISREVERSAL", precision = 1, scale = 0)
    @Stereotype("BOOLEAN")
    @ReadOnly
    private Boolean isReversal;
    
    @Column(name = "ISPARTIAL", precision = 1, scale = 0)
    @Stereotype("BOOLEAN")
    @ReadOnly
    private Boolean isPartial;
    
    @Column(name = "ISADVICE", precision = 1, scale = 0)
    @Stereotype("BOOLEAN")
    @ReadOnly
    private Boolean isAdvice;
    
    // ========== CATEGORY ==========
    
    @Column(name = "CATEGORYCODE", length = 100)
    @ReadOnly
    private String categoryCode;
    
    @Column(name = "CATEGORYTEXT", length = 4000)
    @Stereotype("MEMO")
    @ReadOnly
    private String categoryText;
    
    // ========== CARD INFO ==========
    
    @Column(name = "CUSTCARDPAN", length = 20)
    @ReadOnly
    private String custCardPan;
    
    @Column(name = "CUSTCARDENTRYMODE", length = 100)
    @ReadOnly
    private String custCardEntryMode;
    
    // ========== TERMINAL INFO ==========
    
    @Column(name = "TERMTYPE", length = 100)
    @ReadOnly
    private String termType;
    
    @Column(name = "TERMNAME", length = 16)
    @ReadOnly
    private String termName;
    
    @Column(name = "TERMCOUNTRYID", precision = 9, scale = 0)
    @ReadOnly
    private Long termCountryId;
    
    @Column(name = "MCCID", precision = 9, scale = 0)
    @ReadOnly
    private Long mccId;
    
    // ========== AMOUNTS ==========
    
    @Column(name = "CUSTAMT")
    @ReadOnly
    private Double custAmt;
    
    @Column(name = "CUSTCCY", precision = 9, scale = 0)
    @ReadOnly
    private Long custCcy;
    
    @Column(name = "CLEARAMT")
    @ReadOnly
    private Double clearAmt;
    
    @Column(name = "CLEARCCY", precision = 9, scale = 0)
    @ReadOnly
    private Long clearCcy;
    
    @Column(name = "TERMAMT")
    @ReadOnly
    private Double termAmt;
    
    @Column(name = "TERMCCY", precision = 9, scale = 0)
    @ReadOnly
    private Long termCcy;
    
    @Column(name = "DESTCLEARAMT")
    @ReadOnly
    private Double destClearAmt;
    
    @Column(name = "DESTCLEARCCY", precision = 9, scale = 0)
    @ReadOnly
    private Long destClearCcy;
    
    // ========== INTERCHANGE FEE ==========
    
    @Column(name = "ICHGFEEAMT")
    @ReadOnly
    private Double ichgFeeAmt;
    
    @Column(name = "ICHGFEECCY", precision = 9, scale = 0)
    @ReadOnly
    private Long ichgFeeCcy;
    
    @Column(name = "ICHGFEECATEGORYCODE", length = 100)
    @ReadOnly
    private String ichgFeeCategoryCode;
    
    @Column(name = "ICHGFEERULE", length = 100)
    @ReadOnly
    private String ichgFeeRule;
    
    @Column(name = "ICHGFEEARRANGEMENT", length = 100)
    @ReadOnly
    private String ichgFeeArrangement;
    
    @Column(name = "ICHGFEEDESC", length = 100)
    @ReadOnly
    private String ichgFeeDesc;
    
    // ========== RESULT INFO ==========
    
    @Column(name = "EXTRESULT", length = 250)
    @ReadOnly
    private String extResult;
    
    @Column(name = "APPROVALCODE", length = 10)
    @ReadOnly
    private String approvalCode;
    
    @Column(name = "DECLINEPHASE", length = 100)
    @ReadOnly
    private String declinePhase;
    
    @Column(name = "DECLINER", length = 1000)
    @ReadOnly
    private String decliner;
    
    @Column(name = "RESULTCOMMENT", length = 4000)
    @Stereotype("MEMO")
    @ReadOnly
    private String resultComment;
    
    // ========== REQUEST & RESPONSE (CLOB) ==========
    
    @Lob
    @Column(name = "REQUESTLOB")
    @Hidden
    private String requestLob;
    
    @Lob
    @Column(name = "RESPONSELOB")
    @Hidden
    private String responseLob;
    
    @Column(name = "REQUESTSTR", length = 4000)
    @Hidden
    private String requestStr;
    
    @Column(name = "RESPONSESTR", length = 4000)
    @Hidden
    private String responseStr;
    
    // ========== PERFORMANCE ==========
    
    @Column(name = "DBDURATION", precision = 9, scale = 0)
    @ReadOnly
    private Long dbDuration;
    
    @Column(name = "CPUDURATION", precision = 9, scale = 0)
    @ReadOnly
    private Long cpuDuration;
    
    @Column(name = "EXTDURATION", precision = 9, scale = 0)
    @ReadOnly
    private Long extDuration;
    
    // ========== COMPUTED FIELDS FOR DISPLAY ==========
    
    /**
     * Hiển thị Kind dễ đọc (010 → Cash Withdrawal, 020 → Deposit,...)
     */
    @ReadOnly
    @Transient
    public String getKindDisplay() {
        if (kind == null || kind.length() < 3) {
            return kind;
        }
        
        String prefix = kind.substring(0, 3);
        String suffix = kind.length() > 3 ? " (" + kind.substring(3) + ")" : "";
        
        switch (prefix) {
            case "010":
                return "Cash Withdrawal" + suffix;
            case "020":
                return "Deposit" + suffix;
            case "110":
                return "Purchase" + suffix;
            case "132":
                return "Payment" + suffix;
            default:
                return kind;
        }
    }
    
    /**
     * Hiển thị Result dễ đọc (00000/00001 → Approved, còn lại → Declined)
     */
    @ReadOnly
    @Transient
    public String getResultDisplay() {
        if (result == null) {
            return "";
        }
        
        if ("00000".equals(result) || "00001".equals(result)) {
            return "Approved";
        }
        
        return "Declined - " + result;
    }
    
    /**
     * Hiển thị Request (ưu tiên requestLob, fallback requestStr)
     */
    @Stereotype("MEMO")
    @ReadOnly
    @Transient
    @LabelFormat(LabelFormatType.NO_LABEL)
    public String getRequestDisplay() {
        if (requestLob != null && !requestLob.trim().isEmpty()) {
            return requestLob;
        }
        return requestStr != null ? requestStr : "";
    }
    
    /**
     * Hiển thị Response (ưu tiên responseLob, fallback responseStr)
     */
    @Stereotype("MEMO")
    @ReadOnly
    @Transient
    @LabelFormat(LabelFormatType.NO_LABEL)
    public String getResponseDisplay() {
        if (responseLob != null && !responseLob.trim().isEmpty()) {
            return responseLob;
        }
        return responseStr != null ? responseStr : "";
    }
    
    @Override
    public String toString() {
        return id + " - " + kind + " - " + result;
    }
}