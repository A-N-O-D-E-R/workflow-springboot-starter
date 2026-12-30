package com.anode.workflow.example.controller;

import com.anode.workflow.spring.autoconfigure.scanner.TaskScanner;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lists the {@code @Task} beans the starter discovered. */
@RestController
@RequestMapping("/api/debug")
@RequiredArgsConstructor
public class DebugController {

    private final TaskScanner taskScanner;

    @GetMapping("/tasks")
    public List<String> tasks() {
        return taskScanner.getRegistry().keySet().stream().sorted().toList();
    }
}
