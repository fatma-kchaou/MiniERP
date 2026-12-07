package tn.minierp.sales.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.sales.domain.CompanySettings;

public interface CompanySettingsRepository extends JpaRepository<CompanySettings, Long> {
}
