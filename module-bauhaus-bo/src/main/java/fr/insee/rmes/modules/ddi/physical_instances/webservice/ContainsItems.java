package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = ContainsItems.Validator.class)
@Target(PARAMETER)
@Retention(RUNTIME)
public @interface ContainsItems {

    String message() default "items is required";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ContainsItems, Ddi4Response> {
        @Override
        public boolean isValid(Ddi4Response value, ConstraintValidatorContext context) {
            return value == null || !value.items().isEmpty();
        }
    }
}
