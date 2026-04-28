package backend.controller;

import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.SignUpRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    @GetMapping("/demo")
    public String demo() {
        return "You are authenticated";
    }

    @PostMapping("/auth/login")
    public ResponseEntity<String> login(@RequestBody @Valid LoginRequest loginRequest) {

    }

    @PostMapping("/auth/signup")
    public ResponseEntity<String> signup(@RequestBody @Valid SignUpRequest signUpRequest) {



    }

}
