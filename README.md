# Split Bill API

Spring Boot REST API for managing shared expenses in a group and working out who owes whom.

- **GitHub username:** `Aldhi1211`
- **Service charge:** `service_charge_pct = 1` (1%). Computed in code: lower-cased username → sum of code points (`97+108+100+104+105+49+50+49+49 = 711`) → `711 % 10 = 1`. The username comes from the `app.github-username` property.

Java 17+, Spring Boot 3.4, Maven. All money is `BigDecimal` (scale 2, `HALF_UP`). Data is held in memory.

## Build and run

```bash
./mvnw test              # unit tests
./mvnw package           # build target/split-bill-api-1.0.0.jar
java -jar target/split-bill-api-1.0.0.jar
```

With Docker (multi-stage build, listens on port **4110**):

```bash
docker build -t split-bill-api .
docker run --rm -p 4110:4110 split-bill-api
```

JSON uses `snake_case` for both requests and responses.

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/groups` | Create a group with participants |
| GET | `/api/groups/{id}` | Get a group |
| POST | `/api/groups/{id}/expenses` | Add an expense (equal / percentage / exact split) |
| GET | `/api/groups/{id}/expenses` | List expenses (with `created_at` audit timestamp) |
| GET | `/api/groups/{id}/settlement` | Balances, minimal transfers, category summary, service charge |
| POST | `/api/groups/{id}/payments` | Record a payment that settles (part of) a debt |
| GET | `/api/groups/{id}/payments` | List recorded payments |

### Examples

```bash
# 1. Create a group
curl -s -X POST localhost:4110/api/groups -H 'Content-Type: application/json' \
  -d '{"name":"Bali Trip","participants":["Ana","Budi","Cici"]}'
# -> copy the "id" and export it
export GID=<id>
```

```bash
# 2. Equal split between everyone (default)
curl -s -X POST localhost:4110/api/groups/$GID/expenses -H 'Content-Type: application/json' \
  -d '{"description":"Dinner","amount":90.50,"paid_by":"Ana","category":"food"}'
```

```bash
# 3. Percentage split between some participants
curl -s -X POST localhost:4110/api/groups/$GID/expenses -H 'Content-Type: application/json' \
  -d '{"description":"Taxi","amount":40,"paid_by":"Budi","category":"transport","split_type":"PERCENTAGE",
       "shares":[{"participant":"Ana","value":50},{"participant":"Cici","value":50}]}'
```

```bash
# 4. Exact amounts (must add up to the expense amount)
curl -s -X POST localhost:4110/api/groups/$GID/expenses -H 'Content-Type: application/json' \
  -d '{"description":"Snacks","amount":25,"paid_by":"Cici","split_type":"EXACT",
       "shares":[{"participant":"Ana","value":10},{"participant":"Budi","value":15}]}'
```

```bash
# 5. Settlement summary
curl -s localhost:4110/api/groups/$GID/settlement
```

Example response (after steps 1-3):

```json
{
  "group_id": "…", "group_name": "Bali Trip",
  "total_expenses": 130.50,
  "service_charge_pct": 1,
  "service_charge_amount": 1.31,
  "settled": false,
  "balances": [
    {"participant": "Ana",  "paid": 90.50, "owed": 50.17, "net": 40.33},
    {"participant": "Budi", "paid": 40.00, "owed": 30.17, "net": 9.83},
    {"participant": "Cici", "paid": 0.00,  "owed": 50.16, "net": -50.16}
  ],
  "transactions": [
    {"from": "Cici", "to": "Ana",  "amount": 40.33},
    {"from": "Cici", "to": "Budi", "amount": 9.83}
  ],
  "category_summary": {"food": 90.50, "transport": 40.00}
}
```

```bash
# 6. Record a payment (reduces outstanding balances)
curl -s -X POST localhost:4110/api/groups/$GID/payments -H 'Content-Type: application/json' \
  -d '{"from":"Cici","to":"Ana","amount":20}'
```

Errors return `{"timestamp", "status", "error", "details": [...]}` with 400 (validation / bad split / overpayment) or 404 (unknown group).

## How it works

- **Split strategies:** `EQUAL`, `PERCENTAGE` (must total 100) and `EXACT` (must total the expense). Rounding remainders are distributed one cent at a time, so shares always add up exactly to the expense.
- **Settlement optimisation:** net balances (`paid - owed + payments sent - payments received`) are matched largest debtor to largest creditor, which settles at least one person per transfer, so n people need at most n-1 transfers.
- **Payments:** a payment may not exceed what the payer owes overall or what the receiver is still owed.
- **Service charge:** `service_charge_amount = total_expenses × pct / 100`, rounded to 2 decimals. It is reported alongside the settlement; it does not change the transfers.
- **Structure:** `web` (controllers, error handling) → `service` (`GroupService` orchestration; `SplitCalculator`, `SettlementCalculator`, `ServiceChargeCalculator` are pure and unit tested) → `repository` (in-memory).

## Submission question

**What was the hardest design decision you made while building this, and what trade-off did you accept?**

The hardest decision was how to produce the settlement while keeping the money exact. Splitting an amount like 100.00 between three people cannot be done evenly in cents, so I allocate the shares in cents and hand the leftover cents out one by one; the shares always sum to the expense, at the cost of one person paying a cent more. For the settlement itself I chose a greedy largest-debtor/largest-creditor match: it guarantees at most n-1 transfers and is easy to reason about and test, but it is not always the absolute minimum (that is NP-hard in general). I also stored everything in memory to keep the focus on the domain logic, accepting that data is lost on restart and that I used per-group locking rather than a real database transaction.

## Testing with Bruno

Open the `bruno/` folder as a collection in [Bruno](https://www.usebruno.com), choose the **local** environment (`http://localhost:4110`) and run the collection in order. Request 01 stores the new group id in `groupId`, which the following requests reuse. Or from the CLI: `cd bruno && npx @usebruno/cli run --env local`.
