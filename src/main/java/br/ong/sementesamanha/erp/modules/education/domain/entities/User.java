package br.ong.sementesamanha.erp.modules.education.domain.entities;

import br.ong.sementesamanha.erp.modules.education.domain.entities.base.Auditable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "usuarios", schema = "sistema")
@Getter
@Setter
public class User extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "login")
    private String login;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "senha_hash")
    private String passwordHash;

    @Column(name = "ativo")
    private boolean active;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<UserGroup> userGroups = new HashSet<>();

    public Set<AccessGroup> getGroups() {
        if (userGroups == null) {
            return Collections.emptySet();
        }
        return userGroups.stream()
                .map(UserGroup::getGroup)
                .collect(Collectors.toSet());
    }

    public void setGroups(Set<AccessGroup> groups) {
        assignGroups(groups, null);
    }

    public void assignGroups(Set<AccessGroup> groups, Long fallbackCreatedBy) {
        if (this.userGroups == null) {
            this.userGroups = new HashSet<>();
        }
        Set<AccessGroup> target = groups != null ? groups : Collections.emptySet();
        Set<Long> targetIds = target.stream().map(AccessGroup::getId).collect(Collectors.toSet());

        this.userGroups.removeIf(ug -> ug.getGroup() == null || !targetIds.contains(ug.getGroup().getId()));

        Set<Long> existingIds = this.userGroups.stream()
                .map(ug -> ug.getGroup().getId())
                .collect(Collectors.toSet());

        for (AccessGroup group : target) {
            if (!existingIds.contains(group.getId())) {
                this.userGroups.add(new UserGroup(this, group, fallbackCreatedBy));
            }
        }
    }
}
