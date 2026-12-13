package org.acme.inspection.entity;

import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "inspection_items")
public class InspectionItemEntity extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inspection_id", nullable = false)
    public InspectionEntity inspection;

    @Column(name = "point_code", nullable = false)
    public String pointCode;

    @Column(nullable = false)
    public String condition;

    @Column
    public String note;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "photo_refs", columnDefinition = "jsonb", nullable = false)
    public List<String> photoRefs = new ArrayList<>();

}
