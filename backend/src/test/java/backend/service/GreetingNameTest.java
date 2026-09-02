package backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.entity.Profile;
import backend.entity.User;
import org.junit.jupiter.api.Test;

class GreetingNameTest {

    @Test
    void firstNameOfReturnsTrimmedProfileFirstName() {
        Profile profile = new Profile();
        profile.setFirstName("  Ada  ");
        User user = new User();
        user.setEmail("ada@gmail.com");
        user.setProfile(profile);

        assertThat(GreetingName.firstNameOf(user)).isEqualTo("Ada");
    }

    @Test
    void firstNameOfIgnoresEmailAndMissingProfile() {
        User withoutProfile = new User();
        withoutProfile.setEmail("ada@gmail.com");

        Profile emailAsName = new Profile();
        emailAsName.setFirstName("ada@gmail.com");
        User withEmailName = new User();
        withEmailName.setProfile(emailAsName);

        assertThat(GreetingName.firstNameOf(null)).isNull();
        assertThat(GreetingName.firstNameOf(withoutProfile)).isNull();
        assertThat(GreetingName.firstNameOf(withEmailName)).isNull();
        assertThat(GreetingName.sanitized("  ")).isNull();
    }
}
