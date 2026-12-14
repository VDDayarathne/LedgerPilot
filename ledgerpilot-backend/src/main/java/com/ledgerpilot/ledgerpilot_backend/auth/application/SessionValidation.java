package com.ledgerpilot.ledgerpilot_backend.auth.application;
import com.ledgerpilot.ledgerpilot_backend.auth.persistence.RefreshSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class SessionValidation {
    private final RefreshSessionRepository sessions;
    public SessionValidation(RefreshSessionRepository s){sessions=s;}
    @Transactional(readOnly=true)
    public boolean active(String id,String user){return id!=null&&user!=null&&sessions.findByIdAndUserId(id,user).map(s->s.active()&&s.getUser().isEnabled()).orElse(false);}
}
