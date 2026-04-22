package backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    @GetMapping("/demo")
    public String demo() {
        return "You are authenticated";
    }

    @GetMapping("/login")
    public String login() {
        return "Trying to login enter credentials";
    }
    @GetMapping("/signup")
    public String signup() {
        return "Trying to sign up, enter credentials";
    }

}
