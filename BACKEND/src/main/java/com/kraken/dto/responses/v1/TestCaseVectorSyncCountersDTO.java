/**
 * DTO de respuesta que representa los contadores asociados al proceso de sincronización de vectores de casos de prueba.
 * Este DTO se utiliza en operaciones de consulta para devolver métricas relacionadas con la sincronización de vectores de casos de prueba, proporcionando una visión clara
 * sobre los elementos que deben sincronizarse, actualizarse o eliminarse según su estado.
*/
package com.kraken.dto.responses.v1;

public record TestCaseVectorSyncCountersDTO(
        long approvedToSync,
        long approvedToUpdate,
        long disapprovedToDelete,
        long deletedToDelete
) {}

