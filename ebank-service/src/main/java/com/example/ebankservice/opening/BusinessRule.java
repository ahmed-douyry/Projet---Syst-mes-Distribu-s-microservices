package com.example.ebankservice.opening;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "business_rule")
public class BusinessRule {
    @Id @Column(name = "rule_key", length = 80) private String key;
    @Column(name = "rule_value", nullable = false, length = 100) private String value;
    @Column(name = "updated_by", nullable = false, length = 128) private String updatedBy;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    protected BusinessRule() { }
    public BusinessRule(String key, String value, String updatedBy) { this.key = key; this.value = value; this.updatedBy = updatedBy; this.updatedAt = Instant.now(); }
    public void update(String value, String updatedBy) { this.value = value; this.updatedBy = updatedBy; this.updatedAt = Instant.now(); }
    public String getKey() { return key; }
    public String getValue() { return value; }
    public String getUpdatedBy() { return updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
}
