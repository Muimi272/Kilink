package club.muimi.kilink.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping("/home")
    public String home() {
        return "home";
    }

    @GetMapping("/")
    public String index() {
        return "home";
    }

    @GetMapping("/backLogin")
    public String backLogin() {
        return "backLogin";
    }

    @GetMapping("/back/dashboard")
    public String back() {
        return "back";
    }

}
