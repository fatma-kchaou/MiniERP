package tn.minierp.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.inventory.domain.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    boolean existsByNameIgnoreCase(String name);
}
