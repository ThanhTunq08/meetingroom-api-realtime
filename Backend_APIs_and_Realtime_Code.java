// Project: Meeting Room Backend (Spring Boot)
// This single file contains representative Java classes (controllers, websocket config, DTOs)
// Split them into separate files in your project structure (packages shown in comments).

/*
  Dependencies (Maven / Gradle):
  - spring-boot-starter-web
  - spring-boot-starter-websocket
  - spring-boot-starter-actuator (optional)
  - spring-boot-starter-data-jpa
  - spring-boot-starter-validation
  - lombok
  - mysql-connector-java
*/

// -----------------------------------------------------------------------------
// File: WebSocketConfig.java
// package: com.example.meeting.config
// -----------------------------------------------------------------------------
package com.example.meeting.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Enable simple broker for topics (in-memory). For scale, use RabbitMQ / Redis.
        config.enableSimpleBroker("/topic");
        // Application destination prefix for @MessageMapping
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // SockJS fallback endpoint
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }
}

// -----------------------------------------------------------------------------
// File: ChatController.java
// package: com.example.meeting.websocket
// -----------------------------------------------------------------------------
package com.example.meeting.websocket;

import com.example.meeting.webdto.ChatMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class ChatController {

    private final SimpMessagingTemplate template;

    // When client sends to /app/chat/{roomCode}
    @MessageMapping("/chat/{roomCode}")
    public void sendMessage(@DestinationVariable String roomCode, @Payload ChatMessage message) {
        // Optionally process / persist message via ChatService
        // Forward to subscribers on /topic/room-{roomCode}
        template.convertAndSend("/topic/room-" + roomCode, message);
    }
}

// -----------------------------------------------------------------------------
// File: UserController.java
// package: com.example.meeting.controllers
// -----------------------------------------------------------------------------
package com.example.meeting.controllers;

import com.example.meeting.services.UserService;
import com.example.meeting.webdto.ApiResponse;
import com.example.meeting.webdto.LoginRequest;
import com.example.meeting.webdto.RegisterRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse> register(@Validated @RequestBody RegisterRequest req) {
        boolean ok = userService.register(req.getUsername(), req.getPassword(), req.getDisplayName());
        if (!ok) return ResponseEntity.badRequest().body(new ApiResponse(false, "username already exists"));
        return ResponseEntity.ok(new ApiResponse(true, "registered"));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse> login(@Validated @RequestBody LoginRequest req) {
        String token = userService.login(req.getUsername(), req.getPassword());
        if (token == null) return ResponseEntity.status(401).body(new ApiResponse(false, "invalid credentials"));
        return ResponseEntity.ok(new ApiResponse(true, token));
    }

    @GetMapping("/all")
    public ResponseEntity<List<String>> allUsers() {
        return ResponseEntity.ok(userService.listUsernames());
    }
}

// -----------------------------------------------------------------------------
// File: MeetingController.java
// package: com.example.meeting.controllers
// -----------------------------------------------------------------------------
package com.example.meeting.controllers;

import com.example.meeting.services.MeetingService;
import com.example.meeting.webdto.ApiResponse;
import com.example.meeting.webdto.CreateMeetingRequest;
import com.example.meeting.webdto.JoinMeetingRequest;
import com.example.meeting.webdto.MeetingInfoDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/meetings")
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;

    @PostMapping("/create")
    public ResponseEntity<MeetingInfoDto> create(@Validated @RequestBody CreateMeetingRequest req) {
        MeetingInfoDto info = meetingService.createMeeting(req.getHostUsername(), req.getTitle());
        // create -> returns roomCode and link
        return ResponseEntity.created(URI.create("/api/meetings/" + info.getRoomCode())).body(info);
    }

    @PostMapping("/join")
    public ResponseEntity<ApiResponse> join(@Validated @RequestBody JoinMeetingRequest req) {
        boolean ok = meetingService.joinMeeting(req.getRoomCode(), req.getUsername());
        if (!ok) return ResponseEntity.badRequest().body(new ApiResponse(false, "join failed: invalid room or full"));
        return ResponseEntity.ok(new ApiResponse(true, "joined"));
    }

    @PostMapping("/leave")
    public ResponseEntity<ApiResponse> leave(@Validated @RequestBody JoinMeetingRequest req) {
        boolean ok = meetingService.leaveMeeting(req.getRoomCode(), req.getUsername());
        if (!ok) return ResponseEntity.badRequest().body(new ApiResponse(false, "leave failed"));
        return ResponseEntity.ok(new ApiResponse(true, "left"));
    }

    @GetMapping("/list")
    public ResponseEntity<List<MeetingInfoDto>> list() {
        return ResponseEntity.ok(meetingService.listActiveMeetings());
    }
}

// -----------------------------------------------------------------------------
// File: DTOs (webdto package)
// package: com.example.meeting.webdto
// -----------------------------------------------------------------------------
package com.example.meeting.webdto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse {
    private boolean success;
    private String message;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {
    private String username;
    private String password;
    private String displayName;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {
    private String username;
    private String password;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateMeetingRequest {
    private String hostUsername;
    private String title; // optional
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class JoinMeetingRequest {
    private String roomCode;
    private String username;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MeetingInfoDto {
    private String roomCode;
    private String link; // example: https://yourdomain/room/{roomCode}
    private String title;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {
    private String from;
    private String text;
    private long timestamp;
}

// -----------------------------------------------------------------------------
// Notes:
// - Services (UserService, MeetingService) are assumed implemented in "part 1/2".
// - MeetingService.createMeeting(...) should generate a random roomCode and persist Room entity.
// - MeetingService.joinMeeting(...) should create Participant row and return success.
// - Chat messages are relayed via STOMP topic: /topic/room-{roomCode}
// - Frontend subscribes to /topic/room-{roomCode}; sends messages to /app/chat/{roomCode}

// -----------------------------------------------------------------------------
// Sample application.properties entries:
// spring.datasource.url=jdbc:mysql://localhost:3306/meetingdb?useSSL=false&serverTimezone=UTC
// spring.datasource.username=root
// spring.datasource.password=yourpassword
// spring.jpa.hibernate.ddl-auto=update
// -----------------------------------------------------------------------------
