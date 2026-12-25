package com.example.library.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

/** Language selection. The texts are in messages.properties (Georgian) and messages_en.properties (English). */
@Configuration
public class LocaleConfig implements WebMvcConfigurer {

    /** Spring MVC looks this bean up by the name "localeResolver". */
    @Bean
    public LocaleResolver localeResolver() {
        return new RequestLocaleResolver();
    }

    /** Remembers the language chosen on the web pages. The REST API stays stateless and sets no cookie. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName(RequestLocaleResolver.LANG_PARAMETER);
        interceptor.setIgnoreInvalidLocale(true);
        registry.addInterceptor(interceptor).excludePathPatterns("/api/**");
    }
}
