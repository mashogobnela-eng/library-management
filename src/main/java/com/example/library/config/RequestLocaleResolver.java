package com.example.library.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.WebUtils;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Chooses the language of a response, in this order:
 * <ol>
 *   <li>{@code ?lang=en} in the URL</li>
 *   <li>the language chosen earlier on the web pages (a cookie, ignored by the stateless REST API)</li>
 *   <li>the {@code Accept-Language} header</li>
 *   <li>Georgian</li>
 * </ol>
 */
public class RequestLocaleResolver implements LocaleResolver {

    public static final String LANG_PARAMETER = "lang";
    public static final Locale GEORGIAN = Locale.forLanguageTag("ka");
    public static final List<Locale> SUPPORTED = List.of(GEORGIAN, Locale.ENGLISH);

    private static final String COOKIE_NAME = "lang";

    private final AcceptHeaderLocaleResolver acceptHeader = new AcceptHeaderLocaleResolver();

    public RequestLocaleResolver() {
        acceptHeader.setSupportedLocales(SUPPORTED);
        acceptHeader.setDefaultLocale(GEORGIAN);
    }

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        // Read from the query string, because getParameter() would also parse the body of a file upload
        Locale fromUrl = supported(UriComponentsBuilder.newInstance().query(request.getQueryString())
                .build().getQueryParams().getFirst(LANG_PARAMETER));
        if (fromUrl != null) {
            return fromUrl;
        }
        if (!request.getRequestURI().startsWith("/api/")) {
            var cookie = WebUtils.getCookie(request, COOKIE_NAME);
            Locale fromCookie = cookie == null ? null : supported(cookie.getValue());
            if (fromCookie != null) {
                return fromCookie;
            }
        }
        return acceptHeader.resolveLocale(request);
    }

    /** Called by LocaleChangeInterceptor when a web page is opened with {@code ?lang=}. */
    @Override
    public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
        Locale supported = locale == null ? null : supported(locale.toLanguageTag());
        if (supported != null && response != null) {
            response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE_NAME, supported.getLanguage())
                    .path("/").maxAge(Duration.ofDays(365)).httpOnly(true).sameSite("Lax").build().toString());
        }
    }

    /** Matches by language only, so "en-US" gives English. Returns null for an unsupported language. */
    private static Locale supported(String languageTag) {
        if (languageTag == null) {
            return null;
        }
        String language = Locale.forLanguageTag(languageTag.replace('_', '-')).getLanguage();
        return SUPPORTED.stream().filter(locale -> locale.getLanguage().equals(language)).findFirst().orElse(null);
    }
}
