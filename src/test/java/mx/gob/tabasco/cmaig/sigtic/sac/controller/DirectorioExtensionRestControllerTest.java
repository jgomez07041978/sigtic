package mx.gob.tabasco.cmaig.sigtic.sac.controller;

import mx.gob.tabasco.cmaig.sigtic.sac.repository.DirectorioPublicoRepository;
import mx.gob.tabasco.cmaig.sigtic.sac.restController.DirectorioExtensionRestController;
import mx.gob.tabasco.cmaig.sigtic.sac.service.DirectorioExtensionServiceImp;
import mx.gob.tabasco.cmaig.sigtic.sas.security.SigticAccessDecisionManager;
import mx.gob.tabasco.cmaig.sigtic.sas.security.UrlFilterInvocationSecurityMetadataSource;
import mx.gob.tabasco.cmaig.sigtic.sas.service.SegPerfilPrivilegioService;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.access.intercept.FilterSecurityInterceptor;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.security.web.csrf.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DirectorioExtensionRestControllerTest {
    private DirectorioPublicoRepository repository;
    private MockMvc mvc;
    private static final String URL = "/api/directorio/contactos/12/extension";

    @BeforeEach
    void setup() {
        repository = mock(DirectorioPublicoRepository.class);
        when(repository.actualizarExtension(anyLong(), anyString())).thenReturn(1);
        FilterSecurityInterceptor security = new FilterSecurityInterceptor();
        security.setSecurityMetadataSource(new UrlFilterInvocationSecurityMetadataSource(
                mock(SegPerfilPrivilegioService.class)));
        security.setAccessDecisionManager(new SigticAccessDecisionManager(
                new MockHttpServletResponse(), new MockServletContext()));
        security.setAuthenticationManager(authentication -> authentication);
        mvc = MockMvcBuilders.standaloneSetup(new DirectorioExtensionRestController(
                new DirectorioExtensionServiceImp(repository)))
                .setMessageConverters(new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter())
                .addFilters(new ExceptionTranslationFilter(new Http403ForbiddenEntryPoint()),
                        new CsrfFilter(new HttpSessionCsrfTokenRepository()), security)
                .build();
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void login(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "test-user", null, Collections.singletonList(new SimpleGrantedAuthority(role))));
    }

    private MockHttpServletRequestBuilder request(String body) {
        HttpSessionCsrfTokenRepository tokens = new HttpSessionCsrfTokenRepository();
        MockHttpServletRequest csrfRequest = new MockHttpServletRequest();
        CsrfToken token = tokens.generateToken(csrfRequest);
        tokens.saveToken(token, csrfRequest, new MockHttpServletResponse());
        return patch(URL).servletPath(URL).session((MockHttpSession) csrfRequest.getSession())
                .header(token.getHeaderName(), token.getToken())
                .contentType("application/json").content(body);
    }

    @Test
    void deniesVisitorsAndEveryOtherRoleEvenWithCsrf() throws Exception {
        mvc.perform(request("{\"extension\":\"123\"}")).andExpect(status().isForbidden());
        for (String role : new String[]{"ROLE_RECURSOS", "ROLE_ADMIN", "ROLE_USER"}) {
            login(role);
            mvc.perform(request("{\"extension\":\"123\"}")).andExpect(status().isForbidden());
        }
        verifyNoInteractions(repository);
    }

    @Test
    void requiresCsrfEvenForAdministrator() throws Exception {
        login("ROLE_ADMIN_SIGTIC");
        mvc.perform(patch(URL).servletPath(URL).contentType("application/json")
                .content("{\"extension\":\"123\"}")).andExpect(status().isForbidden());
        verifyNoInteractions(repository);
    }

    @Test
    void administratorUpdatesOnlySelectedAssignmentAndCanClearExtension() throws Exception {
        login("ROLE_ADMIN_SIGTIC");
        mvc.perform(request("{\"extension\":\"00123\",\"puesto\":\"No cambiar\",\"idUsuario\":99}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.extension").value("00123"))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(request("{\"extension\":\"\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.extension").value(""));
        verify(repository).actualizarExtension(12L, "00123");
        verify(repository).actualizarExtension(12L, "");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsInvalidValuesAndMissingOrHistoricalContact() throws Exception {
        login("ROLE_ADMIN_SIGTIC");
        for (String body : new String[]{"{}", "{\"extension\":null}", "{\"extension\":\"abc\"}",
                "{\"extension\":\"12 3\"}", "{\"extension\":\"123456789012345678901\"}"})
            mvc.perform(request(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(repository);
        when(repository.actualizarExtension(12L, "123")).thenReturn(0);
        mvc.perform(request("{\"extension\":\"123\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Contacto vigente no encontrado."));
        mvc.perform(get(URL).servletPath(URL)).andExpect(status().isMethodNotAllowed());
    }
}
