package backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TestController_delete {

    @GetMapping("/login")
    public String home() {
        return "Hello, Home";
    }
    @GetMapping("/secured")
    public String secured() {
        return "Hello secured";
    }
}
