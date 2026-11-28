package com.agilis.api.infrastructure.web;

import com.agilis.api.application.user.DeleteUserImageUseCase;
import com.agilis.api.application.user.SetUserProfileImageUseCase;
import com.agilis.api.domain.user.UserImageRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Imagens do Usuário", description = "Gerenciamento da foto de perfil do usuário")
@RestController
@RequestMapping("/api/v1/users/me")
public class UserImageController {

    private final SetUserProfileImageUseCase setUserProfileImageUseCase;
    private final DeleteUserImageUseCase deleteUserImageUseCase;
    private final UserImageRepository userImageRepository;

    public UserImageController(
            SetUserProfileImageUseCase setUserProfileImageUseCase,
            DeleteUserImageUseCase deleteUserImageUseCase,
            UserImageRepository userImageRepository
    ) {
        this.setUserProfileImageUseCase = setUserProfileImageUseCase;
        this.deleteUserImageUseCase = deleteUserImageUseCase;
        this.userImageRepository = userImageRepository;
    }

    @GetMapping("/image")
    @Operation(summary = "Retorna a foto de perfil atual do usuário autenticado")
    public ResponseEntity<SetUserProfileImageUseCase.Output> getProfileImage() {
        UUID userId = UUID.fromString(getCurrentUserId());
        List<SetUserProfileImageUseCase.Output> images = userImageRepository.findAllByUserId(userId)
                .stream()
                .map(img -> new SetUserProfileImageUseCase.Output(
                        img.getId().toString(),
                        img.getUserId().toString(),
                        img.getImageUrl()
                ))
                .toList();

        if (images.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(images.get(images.size() - 1));
    }

    @PutMapping("/image")
    @Operation(summary = "Define ou atualiza a foto de perfil do usuário autenticado (substitui a anterior)")
    public ResponseEntity<SetUserProfileImageUseCase.Output> setProfileImage(
            @RequestBody UserImageRequest request
    ) {
        String userId = getCurrentUserId();
        return ResponseEntity.ok(setUserProfileImageUseCase.execute(
                new SetUserProfileImageUseCase.Input(userId, request.imageUrl(), true)
        ));
    }

    @DeleteMapping("/image")
    @Operation(summary = "Remove a foto de perfil do usuário autenticado")
    public ResponseEntity<Void> deleteProfileImage() {
        deleteUserImageUseCase.deleteAllForUser(getCurrentUserId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/images")
    @Operation(summary = "Lista todas as imagens vinculadas ao usuário autenticado")
    public ResponseEntity<List<SetUserProfileImageUseCase.Output>> listImages() {
        UUID userId = UUID.fromString(getCurrentUserId());
        List<SetUserProfileImageUseCase.Output> images = userImageRepository.findAllByUserId(userId)
                .stream()
                .map(img -> new SetUserProfileImageUseCase.Output(
                        img.getId().toString(),
                        img.getUserId().toString(),
                        img.getImageUrl()
                ))
                .toList();
        return ResponseEntity.ok(images);
    }

    @PostMapping("/images")
    @Operation(summary = "Adiciona uma imagem ao perfil do usuário autenticado")
    public ResponseEntity<SetUserProfileImageUseCase.Output> addImage(
            @RequestBody UserImageRequest request
    ) {
        String userId = getCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED).body(setUserProfileImageUseCase.execute(
                new SetUserProfileImageUseCase.Input(userId, request.imageUrl(), false)
        ));
    }

    @DeleteMapping("/images/{imageId}")
    @Operation(summary = "Remove uma imagem específica do usuário autenticado")
    public ResponseEntity<Void> deleteImage(@PathVariable String imageId) {
        deleteUserImageUseCase.deleteById(getCurrentUserId(), imageId);
        return ResponseEntity.noContent().build();
    }

    private String getCurrentUserId() {
        return (String) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();
    }

    @Schema(name = "UserImageRequest")
    public record UserImageRequest(String imageUrl) {}
}
