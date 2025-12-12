package com.yourcompany.cbs.model;

import java.time.*;

import javax.persistence.*;

import org.openxava.annotations.*;
import org.openxava.jpa.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name="SHADOW_PERSON")
@Tab(name="List",
     properties="id, fullName, birthDate")
@View(name="Main",
     members=
     "general { " +
        "id; " +
        "typeId, instId, rid, branchId; " +
        "titleTypeId, title2TypeId; firstName, middleName, lastName, titleSuffixTypeId; " +
        "notes; lastUpdateTime; lastUpdateUserName" +
     " }"
)
public class IndividualSubject {

    @Id
    @Column(name="ID")
    private Long id;

    @Column(name="BIRTHDATE")
    private LocalDate birthDate;

    @Column(name="TITLETYPEID")
    private String titleTypeId;

    @Column(name="TITLE2TYPEID")
    private String title2TypeId;

    @Column(name="FIRSTNAME")
    private String firstName;

    @Column(name="MIDDLENAME")
    private String middleName;

    @Column(name="LASTNAME")
    private String lastName;

    @Column(name="TITLESUFFIXTYPEID")
    private String titleSuffixTypeId;

    @Transient @ReadOnly
    private String typeId;

    @Transient @ReadOnly
    private String instId;

    @Transient @ReadOnly
    private String rid;

    @Transient @ReadOnly
    private String branchId;

    @Transient
    private String notes;

    @Transient
    private LocalDateTime lastUpdateTime;

    @Transient
    private String lastUpdateUserName;

    // ✅ Getter ảo cho fullName (không cần cột DB)
    @Depends("lastName, middleName, firstName")
    @ReadOnly
    @DisplaySize(40)
    public String getFullName() {
        return (lastName != null ? lastName : "") + 
               (middleName != null ? " " + middleName : "") + 
               (firstName != null ? " " + firstName : "");
    }

    @PostLoad
    private void loadDetails() {
        try {
            EntityManager em = XPersistence.getManager();
            Object[] result = (Object[]) em.createNativeQuery(
                "SELECT typeid, instid, rid, branchid, notes, lastupdatetime, lastupdateusername " +
                "FROM SHADOW_SUBJECT WHERE id = :id")
                .setParameter("id", id)
                .getSingleResult();

            typeId = (String) result[0];
            instId = (String) result[1];
            rid = (String) result[2];
            branchId = (String) result[3];
            notes = (String) result[4];
            lastUpdateTime = result[5] != null ? ((java.sql.Timestamp) result[5]).toLocalDateTime() : null;
            lastUpdateUserName = (String) result[6];
        } catch (Exception ignored) {
            // không có record tương ứng thì bỏ qua
        }
    }
}
