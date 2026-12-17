package fr.insee.rmes.modules.users;

import static org.springframework.security.config.Customizer.withDefaults;

import fr.insee.rmes.BauhausConfiguration;
import fr.insee.rmes.modules.organisations.domain.port.serverside.OrganisationsRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.AuthenticationMode;
import fr.insee.rmes.modules.users.domain.DomainAccessPrivilegesChecker;
import fr.insee.rmes.modules.users.domain.DomainUserService;
import fr.insee.rmes.modules.users.domain.port.clientside.AccessPrivilegesCheckerService;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
import fr.insee.rmes.modules.users.domain.port.serverside.RbacFetcher;
import fr.insee.rmes.modules.users.domain.port.serverside.StampChecker;
import fr.insee.rmes.modules.users.domain.port.serverside.UserDecoder;
import fr.insee.rmes.modules.users.infrastructure.DevAuthenticationFilter;
import fr.insee.rmes.modules.users.infrastructure.DevUserProperties;
import fr.insee.rmes.modules.users.infrastructure.JwtProperties;
import fr.insee.rmes.modules.users.infrastructure.LazyPublicEndpointsMatcher;
import fr.insee.rmes.modules.users.infrastructure.OidcUserDecoder;
import fr.insee.rmes.modules.users.infrastructure.RoleClaimExtractor;
import jakarta.servlet.DispatcherType;
import java.util.Collection;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class UserConfiguration {
    private static final Logger logger = LoggerFactory.getLogger(UserConfiguration.class);

    private final Optional<String> allowedOrigin;
    private final BauhausConfiguration bauhausConfiguration;
    private final JwtProperties jwtProperties;
    private final RoleClaimExtractor roleClaimExtractor;
    private final ObjectProvider<DevUserProperties> devUserProperties;

    public UserConfiguration(
            @Value("${fr.insee.rmes.bauhaus.cors.allowedOrigin}") Optional<String> allowedOrigin,
            BauhausConfiguration bauhausConfiguration,
            JwtProperties jwtProperties,
            RoleClaimExtractor roleClaimExtractor,
            ObjectProvider<DevUserProperties> devUserProperties) {
        this.allowedOrigin = allowedOrigin;
        this.bauhausConfiguration = bauhausConfiguration;
        this.jwtProperties = jwtProperties;
        this.roleClaimExtractor = roleClaimExtractor;
        this.devUserProperties = devUserProperties;
    }

    @Bean
    static AnnotationTemplateExpressionDefaults templateExpressionDefaults() {
        return new AnnotationTemplateExpressionDefaults();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        var jwtAuthenticationConverter = new JwtAuthenticationConverter();
        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(this::extractAuthoritiesFromJwt);
        jwtAuthenticationConverter.setPrincipalClaimName(jwtProperties.getIdClaim());
        return jwtAuthenticationConverter;
    }

    /**
     * Matches every request mapped to a handler annotated with
     * {@link fr.insee.rmes.modules.commons.security.PublicEndpoint @PublicEndpoint}. This keeps the
     * public/private decision next to each endpoint instead of in a central URL list; the filter
     * chain only ever references this single matcher.
     */
    @Bean
    public RequestMatcher publicEndpointsMatcher(ObjectProvider<RequestMappingHandlerMapping> handlerMapping) {
        return new LazyPublicEndpointsMatcher(handlerMapping);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, RequestMatcher publicEndpointsMatcher) throws Exception {
        boolean isDev = bauhausConfiguration.authenticationMode() == AuthenticationMode.DEV;

        http.sessionManagement(AbstractHttpConfigurer::disable)
                .cors(withDefaults())
                .csrf(AbstractHttpConfigurer::disable);

        if (isDev) {
            // Pas de resource server en DEV : son filtre passe après celui-ci et substituerait
            // au FAKE_USER le porteur de tout jeton reçu (ex. SSO silencieux sur une session prod).
            http.addFilterBefore(
                    new DevAuthenticationFilter(
                            DevAuthenticationFilter.fakeUserFrom(devUserProperties.getIfAvailable())),
                    UsernamePasswordAuthenticationFilter.class);
        } else {
            http.oauth2ResourceServer(oauth2ResourceServer -> oauth2ResourceServer.jwt(withDefaults()));
        }

        http.authorizeHttpRequests(authorizeHttpRequest -> authorizeHttpRequest
                // The error dispatch only renders the error of a request already let through;
                // refusing it turned every unhandled error into an empty 401 in DEV mode, where
                // DevAuthenticationFilter (OncePerRequestFilter) does not run on that dispatch.
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers("/error")
                .permitAll()
                .requestMatchers(publicEndpointsMatcher)
                .permitAll()
                .requestMatchers(HttpMethod.OPTIONS)
                .permitAll()
                .anyRequest()
                .authenticated());

        logger.info(isDev ? "Development mode with FAKE_USER" : "OpenID authentication activated");

        return http.build();
    }

    private Collection<GrantedAuthority> extractAuthoritiesFromJwt(Jwt jwt) {
        return roleClaimExtractor
                .extractRoles(jwt.getClaims())
                .map(SimpleGrantedAuthority::new)
                .map(GrantedAuthority.class::cast)
                .toList();
    }

    @Bean
    public UserDecoder getProdUserProvider(
            OrganisationsRepository organisationsRepository,
            JwtProperties jwtProperties,
            RoleClaimExtractor roleClaimExtractor) {
        return new OidcUserDecoder(organisationsRepository, jwtProperties, roleClaimExtractor);
    }

    @Bean
    UserService userService(UserDecoder decoder, RbacFetcher rbacFetcher) {
        return new DomainUserService(decoder, rbacFetcher);
    }

    @Bean(value = "propertiesAccessPrivilegesChecker")
    AccessPrivilegesCheckerService accessPrivilegesChecker(
            RbacFetcher rbacFetcher, UserDecoder userDecoder, StampChecker infrastructureStampChecker) {
        return new DomainAccessPrivilegesChecker(rbacFetcher, userDecoder, infrastructureStampChecker);
    }

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {

            @Override
            public void addCorsMappings(CorsRegistry registry) {
                logger.info("Allowed origins : {}", allowedOrigin);
                registry.addMapping("/**")
                        .allowedOrigins(allowedOrigin.orElse(bauhausConfiguration.appHost()))
                        .allowedMethods("*")
                        .allowedHeaders("*")
                        .maxAge(3600);
            }
        };
    }
}
