package com.collegedesk.repository;

import com.collegedesk.domain.*;
import java.util.*;

public interface UserRepository extends BaseRepository<User> {
    Optional<User> findByUsernameIgnoreCase(String username);
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByResetToken(String token);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCase(String email);
    long countByRole(Role role);
    long countByRoleAndActive(Role role, boolean active);
}
