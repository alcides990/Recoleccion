package ama.modulos.comprobantesv2;

import ama.dominio.Comprobante;
import ama.dominio.ComprobantePK;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

/**
 * Pagina la tabla de comprobantes en dos pasos. Primero obtiene solo las claves de la página,
 * ordenando y cortando sobre la tabla de comprobantes (sin joins), y después trae los datos
 * completos únicamente de esas claves. Así la base no une toda la sucursal antes de cortar.
 *
 * Solo aplica cuando el orden y los filtros son de columnas propias de comprobantes; en los demás
 * casos la tabla sigue usando la consulta original.
 */
@Component
public class ComprobantePaginaRapidaV2 {

    private static final Set<String> ORDEN_PROPIO = Set.of(
            "fechaPago", "totalImporte", "razonSocial", "comprobantePK.numeroComprobante");

    private final EntityManager em;
    private final ComprobanteJpaRepositoryV2 comprobantes;

    public ComprobantePaginaRapidaV2(EntityManager em, ComprobanteJpaRepositoryV2 comprobantes) {
        this.em = em;
        this.comprobantes = comprobantes;
    }

    /** true si el orden pedido usa solo columnas propias de comprobantes (sin joins). */
    public static boolean ordenPropio(String campo) {
        return campo != null && ORDEN_PROPIO.contains(campo);
    }

    /** Devuelve la página de comprobantes con sus datos completos, en el orden pedido. */
    public List<Comprobante> pagina(Specification<Comprobante> filtro, String campo, boolean descendente,
            int inicio, int limite) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<ComprobantePK> consulta = cb.createQuery(ComprobantePK.class);
        Root<Comprobante> raiz = consulta.from(Comprobante.class);
        consulta.select(raiz.get("comprobantePK"))
                .where(filtro.toPredicate(raiz, consulta, cb));
        Path<?> ruta = caminho(raiz, campo);
        // Desempate por número de comprobante: sin él, las filas con la misma fecha pueden
        // repetirse o perderse entre páginas.
        Path<?> desempate = raiz.get("comprobantePK").get("numeroComprobante");
        consulta.orderBy(descendente ? cb.desc(ruta) : cb.asc(ruta),
                descendente ? cb.desc(desempate) : cb.asc(desempate));
        List<ComprobantePK> claves = em.createQuery(consulta)
                .setFirstResult(inicio)
                .setMaxResults(limite)
                .getResultList();
        if (claves.isEmpty()) {
            return List.of();
        }
        Specification<Comprobante> porClaves = (r, q, b) -> b.or(claves.stream()
                .map(clave -> coincide(r, b, clave))
                .toArray(Predicate[]::new));
        Map<ComprobantePK, Comprobante> encontrados = comprobantes.findAll(porClaves).stream()
                .collect(Collectors.toMap(Comprobante::getComprobantePK, Function.identity(), (a, b) -> a));
        return claves.stream().map(encontrados::get).filter(Objects::nonNull).toList();
    }

    /** Cantidad de comprobantes que cumplen el filtro, sin joins. */
    public long contar(Specification<Comprobante> filtro) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> consulta = cb.createQuery(Long.class);
        Root<Comprobante> raiz = consulta.from(Comprobante.class);
        consulta.select(cb.count(raiz)).where(filtro.toPredicate(raiz, consulta, cb));
        return em.createQuery(consulta).getSingleResult();
    }

    private static Path<?> caminho(Root<Comprobante> raiz, String campo) {
        Path<?> ruta = raiz;
        for (String parte : campo.split("\\.")) {
            ruta = ruta.get(parte);
        }
        return ruta;
    }

    private static Predicate coincide(Root<Comprobante> r, CriteriaBuilder b, ComprobantePK clave) {
        return b.and(
                b.equal(r.get("comprobantePK").get("numeroComprobante"), clave.getNumeroComprobante()),
                b.equal(r.get("comprobantePK").get("codigoTipoComprobante"), clave.getCodigoTipoComprobante()),
                b.equal(r.get("comprobantePK").get("codigoSerie"), clave.getCodigoSerie()),
                b.equal(r.get("comprobantePK").get("puntoExpedicionPK").get("codigoPuntoExpedicion"),
                        clave.getPuntoExpedicionPK().getCodigoPuntoExpedicion()),
                b.equal(r.get("comprobantePK").get("puntoExpedicionPK").get("codigoSucursal"),
                        clave.getPuntoExpedicionPK().getCodigoSucursal()));
    }
}
