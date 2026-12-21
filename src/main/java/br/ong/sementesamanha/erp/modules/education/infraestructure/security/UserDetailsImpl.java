package br.ong.sementesamanha.erp.modules.education.infraestructure.security;

import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class UserDetailsImpl implements UserDetails {

    private final User user;

    public UserDetailsImpl(User user) {
        this.user = user;
    }

    public Long getId() {
        return user.getId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (user.getGroups() == null) {
            return java.util.Collections.emptyList();
        }
        return user.getGroups().stream()
                .flatMap(group -> {
                    if (group.getPolicies() != null && !group.getPolicies().isEmpty()) {
                        return group.getPolicies().stream()
                                .map(policy -> new SimpleGrantedAuthority("ROLE_" + policy.getName().toUpperCase()));
                    }
                    return Stream.of(new SimpleGrantedAuthority("ROLE_" + group.getName().toUpperCase()));
                })
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    public String getPassword() {
        return user.getPasswordHash();
    }

    @Override
    public String getUsername() {
        return user.getLogin();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.isActive();
    }
}
