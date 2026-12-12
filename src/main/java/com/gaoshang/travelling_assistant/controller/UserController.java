package com.gaoshang.travelling_assistant.controller;

import com.gaoshang.travelling_assistant.dto.AvatarDTO;
import com.gaoshang.travelling_assistant.dto.LoginDTO;
import com.gaoshang.travelling_assistant.dto.RegisterDTO;
import com.gaoshang.travelling_assistant.service.UserService;
import com.gaoshang.travelling_assistant.vo.LoginVO;
import com.gaoshang.travelling_assistant.vo.Result;
import com.gaoshang.travelling_assistant.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final StringRedisTemplate stringRedisTemplate;

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterDTO dto) {
        userService.register(dto);
        return Result.ok();
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok(userService.login(dto));
    }

    @GetMapping("/info")
    public Result<UserVO> info() {
        return Result.ok(userService.getCurrentUser());
    }

    @PutMapping("/avatar")
    public Result<UserVO> updateAvatar(@Valid @RequestBody AvatarDTO dto) {
        return Result.ok(userService.updateAvatar(dto.getAvatar()));
    }
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader("Authorization") String token) {
        stringRedisTemplate.delete(token);
        return Result.ok();
    }
}
