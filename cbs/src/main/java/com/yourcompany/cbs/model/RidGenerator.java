package com.yourcompany.cbs.model;

import javax.persistence.*;

import org.openxava.annotations.*;

import lombok.*;

@Entity
@Getter @Setter
@Table(name = "RIDGENERATOR")
@View(name = "Simple", members = "title")
public class RidGenerator {

    @Id
    @Hidden
    @Column(name = "GUID", length = 36)
    private String id;

    @Column(length = 100)
    @Required
    private String title;

    @Override
    public String toString() {
        return title != null ? title : "<no title>";
    }
}
