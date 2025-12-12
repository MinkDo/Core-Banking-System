package com.yourcompany.cbs.model;

import java.io.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_RDX_UPVALREF")
@IdClass(ContractParameter.ContractParameterId.class)
public class ContractParameter {
    
    @Id
    @Column(name = "DEFID", length = 100)
    @Hidden
    private String defId;
    
    @Id
    @Column(name = "OWNERPID", length = 100)
    @Hidden
    private String ownerPid;
    
    @Column(name = "VAL", length = 2000)
    private String val;
    
    @Column(name = "OWNERENTITYID", length = 100)
    @Hidden
    private String ownerEntityId;
    
    // 🔹 Quan hệ ngược về ContractType
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "OWNERPID", referencedColumnName = "ID", insertable = false, updatable = false)
    @ReadOnly
    private ContractType contractType;
    
    // 🔹 Constants cho DEFID
    public static final String DEFID_CAS = "pruVWDRGL7ML7PBDNRTAAN7YHKUNI";
    public static final String DEFID_CURRENCY = "pruPOG52O7FL7PBDNRTAAN7YHKUNI";
    public static final String DEFID_EXCHANGERATE = "pruB5OIHXY6PZCORPFWS47DX3QLLA";
    
    @Override
    public String toString() {
        return defId + " = " + val;
    }
    
    // 🔹 Composite Key Class
    @Getter @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class ContractParameterId implements Serializable {
        private static final long serialVersionUID = 1L;
        private String defId;
        private String ownerPid;
    }
}