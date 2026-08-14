package config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Explicit JPA configuration needed because entities and repositories
 * live in bare packages ("entity", "repository") outside the main
 * com.solvixon_healthcare package that @SpringBootApplication scans by default.
 */
@Configuration
@EntityScan(basePackages = "entity")
@EnableJpaRepositories(basePackages = "repository")
public class JpaConfig {
    // No additional beans needed — annotations do the work
}
