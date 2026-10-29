package ama.dao;

import ama.dominio.UsuarioSistema;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioSistemaDao extends JpaRepository<UsuarioSistema, Integer> {

    @Query("""
           SELECT u FROM UsuarioSistema u
           LEFT JOIN FETCH u.detalleUsuarioSistema dtus
           LEFT JOIN FETCH dtus.rol r
           JOIN FETCH u.sucursal s
           JOIN FETCH s.empresa
           JOIN FETCH s.ciudad
           JOIN FETCH u.estado
           WHERE u.nombre = ?1
           """)
    UsuarioSistema findByNombre(String nombre);

    @Query(value = """
           SELECT u FROM UsuarioSistema u
           JOIN FETCH u.sucursal s
           JOIN FETCH s.empresa
           JOIN FETCH s.ciudad
           JOIN FETCH u.estado
           WHERE u.codigoUsuarioSistema > 0
           """,
           countQuery = "SELECT COUNT(u) FROM UsuarioSistema u WHERE u.codigoUsuarioSistema > 0")
    Page<UsuarioSistema> listar(Pageable pageable);

    @Query(value = """
           SELECT u FROM UsuarioSistema u
           JOIN FETCH u.sucursal s
           JOIN FETCH s.empresa
           JOIN FETCH s.ciudad
           JOIN FETCH u.estado
           WHERE u.codigoUsuarioSistema > 0
             AND (:codigoSucursal IS NULL OR s.codigoSucursal = :codigoSucursal)
             AND (:excluirRoot = false OR NOT EXISTS (
                   SELECT d.detalleUsuarioSistemaPK.codigoRol
                   FROM DetalleUsuarioSistema d JOIN d.rol r
                   WHERE d.detalleUsuarioSistemaPK.codigoUsuarioSistema = u.codigoUsuarioSistema
                     AND UPPER(r.nombre) = 'ROOT'))
           """,
           countQuery = """
           SELECT COUNT(u) FROM UsuarioSistema u JOIN u.sucursal s
           WHERE u.codigoUsuarioSistema > 0
             AND (:codigoSucursal IS NULL OR s.codigoSucursal = :codigoSucursal)
             AND (:excluirRoot = false OR NOT EXISTS (
                   SELECT d.detalleUsuarioSistemaPK.codigoRol
                   FROM DetalleUsuarioSistema d JOIN d.rol r
                   WHERE d.detalleUsuarioSistemaPK.codigoUsuarioSistema = u.codigoUsuarioSistema
                     AND UPPER(r.nombre) = 'ROOT'))
           """)
    Page<UsuarioSistema> listarFiltrado(@Param("codigoSucursal") Integer codigoSucursal,
            @Param("excluirRoot") boolean excluirRoot, Pageable pageable);

    @Query(value = """
           SELECT u FROM UsuarioSistema u
           JOIN FETCH u.sucursal s
           JOIN FETCH s.ciudad c
           JOIN FETCH u.estado e
           WHERE u.codigoUsuarioSistema > 0
             AND (:codigoSucursal IS NULL OR s.codigoSucursal = :codigoSucursal)
             AND (:excluirRoot = false OR NOT EXISTS (
                   SELECT d.detalleUsuarioSistemaPK.codigoRol
                   FROM DetalleUsuarioSistema d JOIN d.rol r
                   WHERE d.detalleUsuarioSistemaPK.codigoUsuarioSistema = u.codigoUsuarioSistema
                     AND UPPER(r.nombre) = 'ROOT'))
             AND (LOWER(u.nombre) LIKE LOWER(CONCAT('%', :filtro, '%'))
               OR LOWER(s.nombreSucursal) LIKE LOWER(CONCAT('%', :filtro, '%'))
               OR LOWER(c.nombreCiudad) LIKE LOWER(CONCAT('%', :filtro, '%')))
           """, countQuery = """
           SELECT COUNT(u) FROM UsuarioSistema u
           JOIN u.sucursal s
           JOIN s.ciudad c
           WHERE u.codigoUsuarioSistema > 0
             AND (:codigoSucursal IS NULL OR s.codigoSucursal = :codigoSucursal)
             AND (:excluirRoot = false OR NOT EXISTS (
                   SELECT d.detalleUsuarioSistemaPK.codigoRol
                   FROM DetalleUsuarioSistema d JOIN d.rol r
                   WHERE d.detalleUsuarioSistemaPK.codigoUsuarioSistema = u.codigoUsuarioSistema
                     AND UPPER(r.nombre) = 'ROOT'))
             AND (LOWER(u.nombre) LIKE LOWER(CONCAT('%', :filtro, '%'))
               OR LOWER(s.nombreSucursal) LIKE LOWER(CONCAT('%', :filtro, '%'))
               OR LOWER(c.nombreCiudad) LIKE LOWER(CONCAT('%', :filtro, '%')))
           """)
    Page<UsuarioSistema> buscarFiltrado(@Param("codigoSucursal") Integer codigoSucursal,
            @Param("excluirRoot") boolean excluirRoot, @Param("filtro") String filtro,
            Pageable pageable);

    @Query("""
           SELECT COUNT(u) FROM UsuarioSistema u
           WHERE u.codigoUsuarioSistema > 0
             AND (:codigoSucursal IS NULL OR u.sucursal.codigoSucursal = :codigoSucursal)
             AND (:excluirRoot = false OR NOT EXISTS (
                   SELECT d.detalleUsuarioSistemaPK.codigoRol
                   FROM DetalleUsuarioSistema d JOIN d.rol r
                   WHERE d.detalleUsuarioSistemaPK.codigoUsuarioSistema = u.codigoUsuarioSistema
                     AND UPPER(r.nombre) = 'ROOT'))
           """)
    long contarFiltrado(@Param("codigoSucursal") Integer codigoSucursal,
            @Param("excluirRoot") boolean excluirRoot);

    @Query("SELECT COUNT(u) FROM UsuarioSistema u WHERE u.codigoUsuarioSistema > 0")
    long contarUsuariosSistema();

    @Query("SELECT MAX(u.codigoUsuarioSistema) FROM UsuarioSistema u")
    Integer getCodigoUsuarioSistema();
}
