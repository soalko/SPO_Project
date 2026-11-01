package ru.mirea.railway.api.auth;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Политика паролей: 8–72 символа, есть буквы и цифры (72 — предел BCrypt). */
@NotBlank(message = "обязательное поле.")
@Size(min = 8, max = 72, message = "длина пароля должна быть от 8 до 72 символов.")
@Pattern(regexp = "^(?=.*[A-Za-zА-Яа-яЁё])(?=.*\\d).+$", message = "пароль должен содержать буквы и цифры.")
@Constraint(validatedBy = {})
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD})
public @interface PasswordPolicy {

    String message() default "пароль не соответствует политике.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
