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
    public UserDetails loadUserByUsername(String identifier)  {

        Optional<User> user;

        if (isEmail(identifier)) {
            user = userRepository.findUserByEmail(identifier);
        } else {
            user = userRepository.findUserByUsername(identifier);
        }

        return user.map(SecurityUser::new).
                orElseThrow(() -> new UsernameNotFoundException("Username not found" + identifier));
    }

    public static boolean isEmail(String username) {
        Pattern pattern = Pattern.compile("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,4}$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(username);
        return matcher.find();
    }

}
