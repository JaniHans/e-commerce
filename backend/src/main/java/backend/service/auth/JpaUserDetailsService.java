package backend.service.auth;


import backend.entity.User;
import backend.repository.UserRepository;
import backend.security.SecurityUser;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;


public class JpaUserDetailsService implements UserDetailsService {

    public JpaUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username)  {

        Optional<User> user = userRepository.findUserByUsername(username);

        return user.map(SecurityUser::new).
                orElseThrow(() -> new UsernameNotFoundException("Username not found" + username));
    }


}
