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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@AllArgsConstructor
public class JpaUserDetailsService implements UserDetailsService {

    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username)  {

        Optional<User> user;

        if (isEmail(username)) {
            user = userRepository.findUserByEmail(username);
        } else {
            user = userRepository.findUserByUsername(username);
        }

        return user.map(SecurityUser::new).
                orElseThrow(() -> new UsernameNotFoundException("Username not found" + username));
    }

    private boolean isEmail(String username) {
        Pattern pattern = Pattern.compile("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,4}$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(username);
        return matcher.find();
    }

}
