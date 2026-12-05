package com.learning.cloud.controller;

import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.service.RbacService;
import com.learning.cloud.service.UserProfileService;
import com.learning.cloud.vo.UserListItemVo;
import com.learning.cloud.vo.UserProfileVo;
import jakarta.validation.Valid;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * 用户资料 HTTP 接口；DTO 接请求，VO 返回数据，Service 执行业务和 MyBatis-Plus 操作。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserProfileService profiles;
    private final RbacService rbac;
    private final Path uploadDir;

    public UserController(UserProfileService profiles, RbacService rbac,
                          @Value("${app.upload-dir:uploads}") String uploadDir) {
        this.profiles = profiles;
        this.rbac = rbac;
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize().resolve("avatars");
    }

    @GetMapping
    @PreAuthorize("hasAuthority('user:list')")
    public PageResult<UserListItemVo> list(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return profiles.pageUsers(PageQuery.of(page, size));
    }

    @GetMapping("/me")
    @PreAuthorize("hasAuthority('profile:read:self')")
    public UserProfileVo me(@AuthenticationPrincipal String username) {
        return profiles.findProfile(rbac.userId(username));
    }

    @PutMapping("/me")
    @PreAuthorize("hasAuthority('profile:update:self')")
    public UserProfileVo update(@AuthenticationPrincipal String username,
                                @Valid @RequestBody UpdateUserProfileDto request) {
        return profiles.updateProfile(rbac.userId(username), request);
    }

    @PostMapping("/me/avatar")
    @PreAuthorize("hasAuthority('profile:avatar:self')")
    public Map<String, Object> upload(@AuthenticationPrincipal String username,
                                      @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择头像文件");
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!List.of("png", "jpg", "jpeg", "webp", "gif").contains(extension)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "头像仅支持 png、jpg、webp 或 gif");
        }
        Files.createDirectories(uploadDir);
        String fileName = UUID.randomUUID() + "." + extension;
        Files.copy(file.getInputStream(), uploadDir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        String url = "/uploads/avatars/" + fileName;
        profiles.updateAvatar(rbac.userId(username), url);
        return Map.of("url", url);
    }
}
