package com.votaseguro.desktop.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.ConnectionException;
import com.votaseguro.desktop.service.InvalidNationalIdException;
import com.votaseguro.desktop.service.RoleNotAllowedException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ErrorTranslatorTest {

    @Test
    void translatesApiErrorByCodeAndAddsTransactionId() {
        ApiException error = new ApiException(404, "VOTER_NOT_FOUND", "Voter not found", List.of(), "txn-9");

        assertThat(ErrorTranslator.toMessage(error))
                .isEqualTo("No existe un votante con esa cédula.\nCódigo de transacción: txn-9");
    }

    @Test
    void fallsBackToStatusWhenCodeIsUnknown() {
        assertThat(ErrorTranslator.toMessage(new ApiException(403, null, null, List.of(), null)))
                .isEqualTo("No tiene permiso para realizar esta acción.");
        assertThat(ErrorTranslator.toMessage(new ApiException(503, "SOMETHING_NEW", null, List.of(), null)))
                .isEqualTo("Ocurrió un error en el servidor. Intente más tarde.");
    }

    @Test
    void translatesLocalErrors() {
        assertThat(ErrorTranslator.toMessage(new ConnectionException("down", null)))
                .startsWith("No se pudo conectar con el servidor");
        assertThat(ErrorTranslator.toMessage(new RoleNotAllowedException(List.of("VOTER"))))
                .isEqualTo("Esta aplicación es solo para miembros de mesa.");
        assertThat(ErrorTranslator.toMessage(new InvalidNationalIdException("123")))
                .isEqualTo("La cédula ingresada no es una cédula ecuatoriana válida.");
        assertThat(ErrorTranslator.toMessage(new IllegalStateException("boom")))
                .isEqualTo("Ocurrió un error inesperado. Intente nuevamente.");
    }
}
