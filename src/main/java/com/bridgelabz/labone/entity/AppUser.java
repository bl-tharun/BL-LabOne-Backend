
package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class AppUser {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "email", length = 254, nullable = false, unique = true)
    private String email;

    @Column(name = "full_name", length = 160, nullable = false)
    private String fullName;

    @Column(name = "designation_code", length = 40, nullable = false)
    private String designationCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "location_id", length = 36)
    private String locationId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "coe_lab_id", length = 36)
    private String coeLabId;

    @Column(name = "base_code", length = 40)
    private String baseCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "manager_id", length = 36)
    private String managerId;

    @PrePersist
    public void generateId() {

        if (this.id == null) {
            this.id = UUID.randomUUID().toString();
        }
    }
}
