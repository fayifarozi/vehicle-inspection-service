package org.acme.inspection.repository;

import org.acme.inspection.entity.VehicleEntity;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class VehicleRepository implements PanacheRepositoryBase<VehicleEntity, Long> {

    public List<VehicleEntity> listAllOrderedById() {
        return listAll(Sort.by("id").ascending());
    }
}
