package backend.service.userdetails;


import backend.entity.PasswordCredential;
import backend.entity.User;
import backend.repository.PasswordCredentialRepository;
import backend.repository.UserRepository;
import backend.security.SecurityUser;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@AllArgsConstructor
public class JpaUserDetailsService implements UserDetailsService {

    private UserRepository userRepository;
    private PasswordCredentialRepository passwordCredentialRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier)  {

        log.info("Checking the actual identifier coming through the adapter {}", identifier);
        Optional<User> optionalUser;

        if (isEmail(identifier)) {
            optionalUser = userRepository.findUserByEmail(identifier);
        } else {
            optionalUser = userRepository.findUserByUsername(identifier);
        }

        User user = optionalUser.orElseThrow(() -> new UsernameNotFoundException("Username not found" + identifier));

        PasswordCredential credential = passwordCredentialRepository.findByUserId(user.getId())
                .orElseThrow(() -> new UsernameNotFoundException("Username not found" + identifier));

        return new SecurityUser(user, credential.getHashedPassword());
    }

    public static boolean isEmail(String username) {
        Pattern pattern = Pattern.compile("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,4}$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(username);
        return matcher.find();
    }

}
