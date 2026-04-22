package backend.service.auth;


import backend.entity.User;
import backend.repository.UserRepository;
import backend.security.SecurityUser;
import lombok.AllArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@AllArgsConstructor
public class JpaUserDetailsService implements UserDetailsService {

    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username)  {

        Optional<User> user = userRepository.findUserByUsername(username);

        return user.map(SecurityUser::new).
                orElseThrow(() -> new UsernameNotFoundException("Username not found" + username));
    }


}
