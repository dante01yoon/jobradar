package com.jobradar.api;

import com.jobradar.deadletter.DeadLetterEvent;
import com.jobradar.deadletter.DeadLetterReplayService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/dead-letters")
public class DeadLetterAdminController {

    private final DeadLetterReplayService deadLetters;

    public DeadLetterAdminController(DeadLetterReplayService deadLetters) {
        this.deadLetters = deadLetters;
    }

    @GetMapping
    public List<DeadLetterEvent> findAll(
            @RequestParam(defaultValue = "100") int limit) {
        return deadLetters.findAll(limit);
    }

    @PostMapping("/{id}/replay")
    public DeadLetterEvent replay(@PathVariable long id) {
        return deadLetters.replay(id);
    }
}
