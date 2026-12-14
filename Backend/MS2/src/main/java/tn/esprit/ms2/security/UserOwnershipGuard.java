package tn.esprit.ms2.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;

/**
 * Applique CurrentUser.requireAccessTo(userId) a TOUS les endpoints, sans toucher aux controleurs :
 *  - parametre ?userId=... (listes, recommandations du jour) : HandlerInterceptor ;
 *  - champ userId du corps JSON (creation / modification) : RequestBodyAdvice.
 * Un senior qui envoie le userId d'un autre recoit 403.
 */
@ControllerAdvice
@RequiredArgsConstructor
public class UserOwnershipGuard extends RequestBodyAdviceAdapter implements WebMvcConfigurer {

    private final CurrentUser currentUser;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                     @NonNull Object handler) {
                currentUser.requireAccessTo(request.getParameter("userId"));
                return true;
            }
        }).addPathPatterns("/api/**");
    }

    @Override
    public boolean supports(@NonNull MethodParameter parameter, @NonNull Type targetType,
                            @NonNull Class<? extends HttpMessageConverter<?>> converterType) {
        return parameter.getParameterType().isRecord();
    }

    @Override
    @NonNull
    public Object afterBodyRead(@NonNull Object body, @NonNull HttpInputMessage inputMessage,
                                @NonNull MethodParameter parameter, @NonNull Type targetType,
                                @NonNull Class<? extends HttpMessageConverter<?>> converterType) {
        for (RecordComponent component : body.getClass().getRecordComponents()) {
            if (component.getName().equals("userId") && component.getType() == String.class) {
                try {
                    currentUser.requireAccessTo((String) component.getAccessor().invoke(body));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return body;
    }
}
