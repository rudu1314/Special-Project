package com.example.ABC.dto;

import jakarta.validation.constraints.NotNull;

/** 單次啟用/停用規則功能的 request  */
public record UpdateRuleEnabledResquest(
		@NotNull Boolean enabled
) {}
