// Ejemplo de uso de AnonymizationService en un test o componente Spring
package com.sqai.strategies.example;

import com.sqai.strategies.service.AnonymizationService;
import com.sqai.strategies.service.AnonymizationService.AnonymizationResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class AnonymizationExample {

    @Autowired
    private AnonymizationService anonymizationService;

    public void runExample() {
        String input = "Juan Pérez, correo: juan.perez@email.com, cuenta: 1234567890, trabaja en AcmeCorp y usa el sistema Zeus. Jira: https://jira.sqasa.co/browse/PROJ-123";
        AnonymizationResult result = anonymizationService.anonymize(input);
        System.out.println("Texto anonimizado: " + result.anonymizedText());
        System.out.println("Conteos: " + result.counts());
    }
}

/*
--- Ejemplo de entrada:
"Juan Pérez, correo: juan.perez@email.com, cuenta: 1234567890, trabaja en AcmeCorp y usa el sistema Zeus. Jira: https://jira.sqasa.co/browse/PROJ-123"

--- Ejemplo de salida:
Texto anonimizado: [PERSONA], correo: [EMAIL], cuenta: [NUMERO_CUENTA], trabaja en [EMPRESA] y usa el sistema [SERVICIO_INTERNO]. Jira: https://jira.sqasa.co/browse/PROJ-123
Conteos: {PERSONA=1, EMAIL=1, NUMERO_CUENTA=1, EMPRESA=1, SERVICIO_INTERNO=1}

---
Si el texto contiene solo una URL de Jira o GitHub, la salida será igual a la entrada y el conteo será {EXCLUDED=1}.
*/
