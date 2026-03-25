package backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {


    @GetMapping("/login")
   public String login() {
       return null;
   }

    @GetMapping("/login")
    public String signup() {
        return null;
    }
    @GetMapping("/home")
    public String homePageWithoutLogin() {
        return null;
    }


}
