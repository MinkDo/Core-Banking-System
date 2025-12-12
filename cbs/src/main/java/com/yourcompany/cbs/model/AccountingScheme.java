package com.yourcompany.cbs.model;

import java.util.*;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "SHADOW_CAS")
@Views({
    @View(name = "Main",
        members =
            "General { " +
                "guid, code, title;" +
                "instId;" +
                "contractClassGuid;" +
            "};" +
            "AccountRoles { " +
                "accountRoleList;" +
            "}"
    )
})
@Tab(
    name = "Default",
    properties = "code, title, instId",
    defaultOrder = "${code} asc"
)
public class AccountingScheme {
    
    @Id
    @Column(name = "GUID", length = 29)
    private String guid;
    
    @Column(name = "CODE", length = 50)
    private String code;
    
    @Column(name = "TITLE", length = 200)
    private String title;
    
    @Column(name = "INSTID")
    private Long instId;
    
    @Column(name = "CONTRACTCLASSGUID", length = 29)
    private String contractClassGuid;
    
    // Quan hệ với AccountRole
    @OneToMany(mappedBy = "accountingScheme", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @ListProperties("role, regRole, seq")
    private Collection<CasAccountRole> accountRoleList;
    
    @Override
    public String toString() {
        return code != null ? code + " - " + title : "<no scheme>";
    }
}