package ama.dao;

import ama.dominio.Timbrado;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

public interface TimbradoDao extends CrudRepository<Timbrado, Integer> {

    @Query("SELECT MAX(t.codigoTimbrado) as codigoTimbrado FROM Timbrado t ")
    Integer getCodigoTimbrado();
    
    @Query("SELECT t FROM Timbrado t WHERE t= ?1")
    Timbrado getTimbrado(Timbrado timbrado);

    @Query("""
           SELECT DISTINCT t FROM Timbrado t
           JOIN FETCH t.empresa e
           WHERE t.estado.codigoEstado = 1
             AND e.codigoEmpresa = :codigoEmpresa
           ORDER BY t.numeroTimbrado
           """)
    List<Timbrado> listarActivosPorEmpresa(@org.springframework.data.repository.query.Param("codigoEmpresa") Integer codigoEmpresa);

    @Query("""
           SELECT DISTINCT t FROM Timbrado t
           JOIN FETCH t.empresa e
           WHERE e.codigoEmpresa = :codigoEmpresa
             AND (:codigoSucursal IS NULL OR EXISTS (
                 SELECT dt.detalleTimbradoPK.codigoTimbrado
                   FROM DetalleTimbrado dt
                  WHERE dt.detalleTimbradoPK.codigoTimbrado = t.codigoTimbrado
                    AND dt.detalleTimbradoPK.codigoSucursal = :codigoSucursal))
           ORDER BY t.numeroTimbrado
           """)
    List<Timbrado> listarVisiblesPorEmpresaYSucursal(
            @org.springframework.data.repository.query.Param("codigoEmpresa") Integer codigoEmpresa,
            @org.springframework.data.repository.query.Param("codigoSucursal") Integer codigoSucursal);
}
    
