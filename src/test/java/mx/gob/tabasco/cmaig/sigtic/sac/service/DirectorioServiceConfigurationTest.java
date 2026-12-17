package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioFiltro;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.*;
import mx.gob.tabasco.cmaig.sigtic.sac.restController.DirectorioPublicoRestController;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.SimpleTransactionStatus;

import javax.persistence.EntityManagerFactory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DirectorioServiceConfigurationTest {
    @Test
    void extensionServiceUsesCatalogsWriteTransaction() {
        new ApplicationContextRunner().withUserConfiguration(Dependencies.class).run(context -> {
            assertNull(context.getStartupFailure());
            DirectorioExtensionService service = context.getBean(DirectorioExtensionService.class);
            assertTrue(AopUtils.isAopProxy(service));
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("admin", null,
                            java.util.Collections.singletonList(
                                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN_SIGTIC"))));
            try {
                assertEquals("00123", service.actualizar(12L, "00123"));
                PlatformTransactionManager manager = context.getBean(PlatformTransactionManager.class);
                verify(manager, times(2)).getTransaction(argThat(definition -> !definition.isReadOnly()));
                verify(manager, times(2)).commit(any());
            } finally {
                org.springframework.security.core.context.SecurityContextHolder.clearContext();
            }
        });
    }

    @Test
    void springInjectsAllInterfacesIntoControllerWithReadOnlyTransactions() {
        new ApplicationContextRunner().withUserConfiguration(Dependencies.class).run(context -> {
            assertNull(context.getStartupFailure());
            DirectorioPublicoService directorio = context.getBean(DirectorioPublicoService.class);
            DirectorioUsuariosExcelService usuarios = context.getBean(DirectorioUsuariosExcelService.class);
            DirectorioUnidadesExcelService unidades = context.getBean(DirectorioUnidadesExcelService.class);
            assertTrue(AopUtils.isAopProxy(directorio));
            assertTrue(AopUtils.isAopProxy(usuarios));
            assertTrue(AopUtils.isAopProxy(unidades));
            DirectorioFiltro filtro = new DirectorioFiltro();
            assertEquals(0, context.getBean(DirectorioPublicoRestController.class).contactos(filtro).getTotalElements());
            assertEquals(2, context.getBean(DirectorioPublicoRestController.class).opciones().size());
            PlatformTransactionManager manager = context.getBean(PlatformTransactionManager.class);
            verify(manager, times(5)).getTransaction(argThat(TransactionDefinition::isReadOnly));
            verify(manager, times(5)).commit(any());
        });
    }

    @Configuration
    @EnableTransactionManagement
    @Import({DirectorioPublicoServiceImp.class, DirectorioUsuariosExcelServiceImp.class,
            DirectorioUnidadesExcelServiceImp.class, DirectorioPublicoRestController.class,
            DirectorioExtensionServiceImp.class})
    static class Dependencies {
        @Bean
        UsuarioFotoService usuarioFotoService() {
            return mock(UsuarioFotoService.class);
        }

        @Bean("catalogo")
        EntityManagerFactory catalogoEntityManagerFactory() {
            return mock(EntityManagerFactory.class);
        }

        @Bean
        DirectorioPublicoRepository directorioPublicoRepository() {
            DirectorioPublicoRepository repository = mock(DirectorioPublicoRepository.class);
            when(repository.buscar(any())).thenReturn(Page.empty());
            when(repository.actualizarExtension(12L, "00123")).thenReturn(1);
            return repository;
        }

        @Bean("entePublicoRepositorySac")
        EntePublicoRepository entePublicoRepository() {
            return mock(EntePublicoRepository.class);
        }

        @Bean("unidadAdministrativaRepositorySac")
        UnidadAdministrativaRepository unidadAdministrativaRepository() {
            return mock(UnidadAdministrativaRepository.class);
        }

        @Bean
        CatUsuarioEntePublicoRepository catUsuarioEntePublicoRepository() {
            return mock(CatUsuarioEntePublicoRepository.class);
        }

        @Bean
        SacCatUnidadAdministrativaViewRepository sacCatUnidadAdministrativaViewRepository() {
            return mock(SacCatUnidadAdministrativaViewRepository.class);
        }

        @Bean
        UbicacionUnidadAdminRepository ubicacionUnidadAdminRepository() {
            return mock(UbicacionUnidadAdminRepository.class);
        }

        @Bean("catalogosTransactionManager")
        PlatformTransactionManager transactionManager() {
            PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
            when(manager.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
            return manager;
        }
    }
}
