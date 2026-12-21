package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 草稿自动保存响应：{ savedAt }。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DraftSavedDto {

    /** 保存时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime savedAt;
}
