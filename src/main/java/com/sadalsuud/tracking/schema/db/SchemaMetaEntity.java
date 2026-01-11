package com.sadalsuud.tracking.schema.db;

import lombok.*;
import org.hibernate.proxy.HibernateProxy;

import javax.persistence.*;
import java.util.Objects;

@Entity
@Table(name = "schema_meta")
@Getter
@Setter
@ToString
@RequiredArgsConstructor
public class SchemaMetaEntity {

    @Id
    @GeneratedValue
    private Long id;

    private String eventCode;
    private String deviceType;
    private Integer schemaVersion;

    private String propertiesMessage;
    private String status;

    /**
     * Properties 配置的 JSON 表示
     * 方便查看和编辑
     */
    @Lob
    @Column(columnDefinition = "CLOB")
    private String propertiesJson;

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (o == null) return false;
        Class<?> oEffectiveClass = o instanceof HibernateProxy ? ((HibernateProxy) o).getHibernateLazyInitializer().getPersistentClass() : o.getClass();
        Class<?> thisEffectiveClass = this instanceof HibernateProxy ? ((HibernateProxy) this).getHibernateLazyInitializer().getPersistentClass() : this.getClass();
        if (thisEffectiveClass != oEffectiveClass) return false;
        SchemaMetaEntity that = (SchemaMetaEntity) o;
        return getId() != null && Objects.equals(getId(), that.getId());
    }

    @Override
    public final int hashCode() {
        return this instanceof HibernateProxy ? ((HibernateProxy) this).getHibernateLazyInitializer().getPersistentClass().hashCode() : getClass().hashCode();
    }
}
