# ms-loan-service/applications/app-service/src/test/resources/features/loan_management.feature
# Pruebas BDD con Cucumber — competencia "Pruebas"
# Sintaxis Gherkin: Given (contexto) / When (acción) / Then (resultado esperado)

Feature: Gestión de préstamos bancarios
  Como cliente del banco
  Quiero solicitar un préstamo
  Para financiar mis necesidades

  Background:
    Given el servicio de préstamos está activo
    And existe el cliente con id "CUST-001" y score crediticio 720

  # ─── Escenario feliz ───────────────────────────────────────────────────────
  Scenario: Solicitud de préstamo exitosa con buen score crediticio
    Given el cliente "CUST-001" no tiene préstamos activos
    When el cliente solicita un préstamo de 10000000 COP a 36 meses
    Then el préstamo debe ser creado con estado "PENDING"
    And el id del préstamo no debe ser nulo
    And la respuesta debe tener código HTTP 201

  # ─── Evaluación y aprobación ──────────────────────────────────────────────
  Scenario: Aprobación de préstamo con política estándar
    Given existe un préstamo "LOAN-001" en estado "PENDING" del cliente "CUST-001"
    When se evalúa el préstamo "LOAN-001"
    Then el préstamo debe cambiar a estado "APPROVED"
    And la tasa de interés mensual debe ser mayor a 0
    And la tasa de interés mensual debe ser menor a 4.0

  # ─── Rechazo por score insuficiente ───────────────────────────────────────
  Scenario: Rechazo de préstamo por score crediticio insuficiente
    Given el cliente "CUST-002" tiene score crediticio 300
    When el cliente "CUST-002" solicita un préstamo de 5000000 COP a 24 meses
    And se evalúa el préstamo
    Then el préstamo debe cambiar a estado "REJECTED"
    And el motivo de rechazo debe contener "Score insuficiente"

  # ─── Validación de monto máximo ───────────────────────────────────────────
  Scenario: Rechazo por monto superior al permitido para el score
    Given el cliente "CUST-003" tiene score crediticio 500
    When el cliente "CUST-003" solicita un préstamo de 100000000 COP a 60 meses
    And se evalúa el préstamo
    Then el préstamo debe cambiar a estado "REJECTED"
    And el motivo de rechazo debe contener "supera el máximo permitido"

  # ─── Máquina de estados: transición inválida ──────────────────────────────
  Scenario: Error al intentar desembolsar un préstamo rechazado
    Given existe un préstamo "LOAN-002" en estado "REJECTED"
    When se intenta desembolsar el préstamo "LOAN-002"
    Then debe retornar un error con código HTTP 422
    And el mensaje de error debe contener "Transición inválida: REJECTED"

  # ─── Préstamo duplicado ────────────────────────────────────────────────────
  Scenario: Error al solicitar segundo préstamo con uno activo
    Given el cliente "CUST-001" tiene un préstamo en estado "APPROVED"
    When el cliente "CUST-001" solicita un préstamo de 5000000 COP a 12 meses
    Then debe retornar un error con código HTTP 409
    And el mensaje de error debe contener "ya tiene un préstamo activo"

  # ─── Cálculo de cuotas ────────────────────────────────────────────────────
  Scenario Outline: Cálculo correcto de cuota mensual
    When se calcula la cuota para un préstamo de <monto> COP a <plazo> meses con tasa <tasa>%
    Then la cuota mensual debe ser aproximadamente <cuota_esperada> COP

    Examples:
      | monto      | plazo | tasa | cuota_esperada |
      | 10000000   | 12    | 1.2  | 896000         |
      | 10000000   | 36    | 1.5  | 347000         |
      | 50000000   | 60    | 1.8  | 1270000        |

  # ─── Flujo completo E2E ───────────────────────────────────────────────────
  Scenario: Flujo completo: solicitud → aprobación → desembolso
    Given el cliente "CUST-004" con score 800 no tiene préstamos activos
    When el cliente "CUST-004" solicita un préstamo de 20000000 COP a 24 meses
    And se evalúa el préstamo
    And se desembolsa el préstamo
    Then el préstamo debe estar en estado "DISBURSED"
    And debe haberse publicado el evento "loan.disbursed" en Kafka
