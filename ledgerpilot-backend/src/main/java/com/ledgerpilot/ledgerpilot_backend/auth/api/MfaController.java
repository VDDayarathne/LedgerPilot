package com.ledgerpilot.ledgerpilot_backend.auth.api;
import com.ledgerpilot.ledgerpilot_backend.auth.application.MfaService;
import com.ledgerpilot.ledgerpilot_backend.common.security.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.List;
@RestController @RequestMapping("/api/v1/auth/mfa")
public class MfaController {
    private final MfaService mfa;private final CurrentUser user;private final FixedWindowRateLimiter limiter;
    public MfaController(MfaService m,CurrentUser u,FixedWindowRateLimiter l){mfa=m;user=u;limiter=l;}
    public record Proof(@NotBlank @Size(max=100)String password,@Size(max=100)String code){}
    @GetMapping public MfaService.Status status(){return mfa.status(user.id());}
    @PostMapping("/enroll") public MfaService.Enrollment enroll(@Valid @RequestBody Proof p){limit();return mfa.begin(user.id(),p.password());}
    @PostMapping("/enable") public List<String> enable(@Valid @RequestBody Proof p){limit();return mfa.enable(user.id(),p.password(),p.code());}
    @PostMapping("/disable") public void disable(@Valid @RequestBody Proof p){limit();mfa.disable(user.id(),p.password(),p.code());}
    private void limit(){limiter.check("mfa:"+user.id(),5,Duration.ofMinutes(1));}
}
