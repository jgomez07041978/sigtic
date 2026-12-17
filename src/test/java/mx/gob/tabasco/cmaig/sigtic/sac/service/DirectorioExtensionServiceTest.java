package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.repository.DirectorioPublicoRepository;
import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuarioEntePublico;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.Session;
import org.hibernate.hql.internal.ast.HqlParser;
import org.hibernate.hql.internal.ast.ASTQueryTranslatorFactory;
import org.hibernate.hql.spi.QueryTranslator;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.persistence.EntityManager;
import javax.persistence.Entity;
import javax.persistence.Query;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DirectorioExtensionServiceTest {
    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void hibernateGeneratesOracleUpdateWithoutTopLevelJoin() throws Exception {
        EntityManager em = mock(EntityManager.class);
        Query query = mock(Query.class, RETURNS_SELF);
        when(em.createQuery(anyString())).thenReturn(query);
        DirectorioPublicoRepository repository = new DirectorioPublicoRepository();
        ReflectionTestUtils.setField(repository, "entityManager", em);
        repository.actualizarExtension(12L, "11111");
        ArgumentCaptor<String> hql = ArgumentCaptor.forClass(String.class);
        verify(em).createQuery(hql.capture());
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.Oracle12cDialect")
                .applySetting("hibernate.temp.use_jdbc_metadata_defaults", "false")
                .applySetting("hibernate.connection.provider_class",
                        "org.hibernate.engine.jdbc.connections.internal.UserSuppliedConnectionProviderImpl")
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .build();
        try {
            MetadataSources sources = new MetadataSources(registry);
            addEntities(sources, CatUsuarioEntePublico.class, new HashSet<>());
            try (SessionFactoryImplementor factory = (SessionFactoryImplementor)
                    sources.buildMetadata().buildSessionFactory()) {
                QueryTranslator translator = new ASTQueryTranslatorFactory().createQueryTranslator(
                        "extension", hql.getValue(), Collections.emptyMap(), factory, null);
                translator.compile(Collections.emptyMap(), false);
                assertEquals(1, translator.collectSqlStrings().size());
                String sql = translator.collectSqlStrings().get(0).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
                assertTrue(sql.startsWith("update cat_usuario_ente_publico set num_extension_institucional="), sql);
                assertFalse(sql.substring(0, sql.indexOf(" set ")).contains("join"), sql);
                assertTrue(sql.contains("left outer join cat_unidades_administrativas"), sql);
                assertTrue(sql.contains("id_unidad_administrativa is null"), sql);
                assertTrue(sql.contains(" in (select "), sql);
                verifyActualUpdates(factory);
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private static void verifyActualUpdates(SessionFactoryImplementor factory) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:extension;MODE=Oracle")) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE CAT_USUARIOS (ID_USUARIO BIGINT PRIMARY KEY, CVE_ESTATUS VARCHAR(3))");
                statement.execute("CREATE TABLE CAT_ENTES_PUBLICOS (ID_ENTE_PUBLICO BIGINT PRIMARY KEY, CVE_ESTATUS VARCHAR(3))");
                statement.execute("CREATE TABLE CAT_UNIDADES_ADMINISTRATIVAS "
                        + "(ID_UNIDAD_ADMINISTRATIVA BIGINT PRIMARY KEY, CVE_ESTATUS VARCHAR(3))");
                statement.execute("CREATE TABLE CAT_USUARIO_ENTE_PUBLICO "
                        + "(ID_USUARIO_ENTE_PUBLICO BIGINT PRIMARY KEY, ID_USUARIO BIGINT, ID_ENTE_PUBLICO BIGINT, "
                        + "ID_UNIDAD_ADMINISTRATIVA BIGINT, CVE_ESTATUS VARCHAR(3), "
                        + "NUM_EXTENSION_INSTITUCIONAL VARCHAR(20), NUM_TELEFONO_INSTITUCIONAL VARCHAR(20))");
                statement.execute("INSERT INTO CAT_USUARIOS VALUES (1, 'VIG'), (2, 'HIS')");
                statement.execute("INSERT INTO CAT_ENTES_PUBLICOS VALUES (1, 'VIG'), (2, 'HIS')");
                statement.execute("INSERT INTO CAT_UNIDADES_ADMINISTRATIVAS VALUES (1, 'VIG'), (2, 'HIS')");
                statement.execute("INSERT INTO CAT_USUARIO_ENTE_PUBLICO VALUES "
                        + "(12, 1, 1, 1, 'VIG', NULL, '00993'), "
                        + "(13, 1, 1, 1, 'VIG', '456', '00993'), "
                        + "(14, 1, 1, 1, 'HIS', '456', '00993'), "
                        + "(15, 2, 1, 1, 'VIG', '456', '00993'), "
                        + "(16, 1, 2, 1, 'VIG', '456', '00993'), "
                        + "(17, 1, 1, 2, 'VIG', '456', '00993'), "
                        + "(18, 1, 1, NULL, 'VIG', NULL, '00993')");
            }
            try (Session session = factory.withOptions().connection(connection).openSession()) {
                session.beginTransaction();
                DirectorioPublicoRepository repository = new DirectorioPublicoRepository();
                ReflectionTestUtils.setField(repository, "entityManager", session);
                assertNull(extension(connection, 12L));
                assertEquals(1, repository.actualizarExtension(12L, "11111"));
                assertEquals("11111", extension(connection, 12L));
                assertEquals("456", extension(connection, 13L));
                assertEquals(1, repository.actualizarExtension(12L, "00123"));
                assertEquals("00123", extension(connection, 12L));
                assertEquals(1, repository.actualizarExtension(12L, ""));
                assertNull(extension(connection, 12L));
                assertEquals(1, repository.actualizarExtension(18L, "123"));
                assertEquals("123", extension(connection, 18L));
                for (long id : new long[]{14, 15, 16, 17, 99}) {
                    assertEquals(0, repository.actualizarExtension(id, "999"), "Contact " + id);
                    if (id != 99) assertEquals("456", extension(connection, id));
                }
                try (Statement statement = connection.createStatement();
                        ResultSet row = statement.executeQuery("SELECT ID_USUARIO, ID_ENTE_PUBLICO, "
                                + "ID_UNIDAD_ADMINISTRATIVA, CVE_ESTATUS, NUM_TELEFONO_INSTITUCIONAL "
                                + "FROM CAT_USUARIO_ENTE_PUBLICO WHERE ID_USUARIO_ENTE_PUBLICO = 12")) {
                    assertTrue(row.next());
                    assertEquals(1L, row.getLong(1));
                    assertEquals(1L, row.getLong(2));
                    assertEquals(1L, row.getLong(3));
                    assertEquals("VIG", row.getString(4));
                    assertEquals("00993", row.getString(5));
                }
                session.getTransaction().rollback();
            }
        }
    }

    private static String extension(Connection connection, long id) throws Exception {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT NUM_EXTENSION_INSTITUCIONAL "
                        + "FROM CAT_USUARIO_ENTE_PUBLICO WHERE ID_USUARIO_ENTE_PUBLICO = " + id)) {
            assertTrue(row.next());
            return row.getString(1);
        }
    }

    private static void addEntities(MetadataSources sources, Class<?> entity, Set<Class<?>> registered) {
        if (!entity.isAnnotationPresent(Entity.class) || !registered.add(entity)) return;
        sources.addAnnotatedClass(entity);
        for (Field field : entity.getDeclaredFields()) addEntities(sources, field.getType(), registered);
    }

    @Test
    void serviceCannotBeCalledByNonAdministratorDirectly() {
        DirectorioPublicoRepository repository = mock(DirectorioPublicoRepository.class);
        DirectorioExtensionService service = new DirectorioExtensionServiceImp(repository);
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.actualizar(12L, "123")).getRawStatusCode());
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("test", "visitor",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN_SIGTIC"))));
        assertThrows(ResponseStatusException.class, () -> service.actualizar(12L, "123"));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_RECURSOS"))));
        assertThrows(ResponseStatusException.class, () -> service.actualizar(12L, "123"));
        verifyNoInteractions(repository);
    }

    @Test
    void serviceValidatesIdentifiersAndValuesForDirectCalls() {
        DirectorioPublicoRepository repository = mock(DirectorioPublicoRepository.class);
        DirectorioExtensionService service = new DirectorioExtensionServiceImp(repository);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin", null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN_SIGTIC"))));
        for (Long id : new Long[]{null, 0L, -1L})
            assertEquals(400, assertThrows(ResponseStatusException.class,
                    () -> service.actualizar(id, "123")).getRawStatusCode());
        for (String value : new String[]{null, "abc", "12 3", "123456789012345678901"})
            assertThrows(ResponseStatusException.class, () -> service.actualizar(12L, value));
        when(repository.actualizarExtension(12L, "12345678901234567890")).thenReturn(1);
        assertEquals("12345678901234567890", service.actualizar(12L, "12345678901234567890"));
    }

    @Test
    void updateUsesOnlyExtensionAndCurrentRecordsWithWriteTransactions() throws Exception {
        EntityManager em = mock(EntityManager.class);
        Query query = mock(Query.class, RETURNS_SELF);
        when(em.createQuery(anyString())).thenReturn(query);
        when(query.executeUpdate()).thenReturn(1);
        DirectorioPublicoRepository repository = new DirectorioPublicoRepository();
        ReflectionTestUtils.setField(repository, "entityManager", em);
        assertEquals(1, repository.actualizarExtension(12L, "00123"));
        ArgumentCaptor<String> hql = ArgumentCaptor.forClass(String.class);
        verify(em).createQuery(hql.capture());
        String sql = hql.getValue();
        assertEquals("c.numeroExtensionInstitucional = :extension ", sql.split("SET ")[1].split("WHERE")[0]);
        for (String predicate : new String[]{"a.idUsuarioEntePublico = :id", "a.cveEstatus = 'VIG'",
                "p.cveEstatus = 'VIG'", "e.cveEstatus = 'VIG'", "u.estatus = 'VIG'",
                "u.idUnidadAdministrativa IS NULL", "LEFT JOIN a.unidadAdministrativa u"})
            assertTrue(sql.contains(predicate));
        HqlParser parser = HqlParser.getInstance(sql);
        parser.statement();
        parser.getParseErrorHandler().throwQueryException();
        verify(query).setParameter("id", 12L);
        verify(query).setParameter("extension", "00123");
        repository.actualizarExtension(12L, "");
        verify(query).setParameter("extension", null);
        for (Class<?> type : new Class<?>[]{DirectorioPublicoRepository.class, DirectorioExtensionServiceImp.class}) {
            Transactional transaction = type.getMethod(type == DirectorioPublicoRepository.class
                    ? "actualizarExtension" : "actualizar", Long.class, String.class).getAnnotation(Transactional.class);
            assertEquals("catalogosTransactionManager", transaction.value());
            assertFalse(transaction.readOnly());
        }
    }
}
