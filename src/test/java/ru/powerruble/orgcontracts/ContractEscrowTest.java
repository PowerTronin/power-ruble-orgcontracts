package ru.powerruble.orgcontracts;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.powerruble.orgcontracts.ContractState.Contract;
import ru.powerruble.orgcontracts.ContractState.ContractStatus;

public final class ContractEscrowTest {
    private final ContractBook state = new ContractBook();
    private final UUID creator = UUID.randomUUID();
    private final Map<UUID, Long> balances = new HashMap<>();
    private int calls;

    public static void main(String[] args) {
        new ContractEscrowTest().checkCreation();
    }

    private void checkCreation() {
        balances.put(creator, 100L);
        checkFailure(101L, false, "insufficient funds");
        Contract existing = create(30L, false);
        check(existing.id() == 1 && calls == 2 && balances.get(creator) == 70L, "single debit");
        check(balances.get(existing.escrowAccountId()) == 30L, "full escrow");
        check(state.getContract(existing.id()).orElseThrow().status() == ContractStatus.OPEN, "open");
        check(state.openContractsForCreator(creator) == 1, "one slot");

        checkFailure(71L, false, "insufficient funds");
        checkFailure(50L, true, "transfer error");

        Contract retry = create(70L, false);
        check(retry.id() == existing.id() + 1, "failed attempts consumed ids");
        check(calls == 5 && balances.get(creator) == 0L, "exact balance retry");
        check(balances.get(retry.escrowAccountId()) == 70L, "retry escrow");
        check(balances.get(existing.escrowAccountId()) == 30L, "existing escrow");
        check(state.allContracts().equals(List.of(existing, retry)), "published contracts");
        check(state.openContractsForCreator(creator) == 2, "two slots");
    }

    private void checkFailure(long reward, boolean fail, String expected) {
        Map<UUID, Long> before = Map.copyOf(balances);
        List<Contract> existing = state.allContracts();
        int attempts = calls;
        try {
            create(reward, fail);
            throw new AssertionError("Expected " + expected);
        } catch (IllegalStateException error) {
            check(expected.equals(error.getMessage()), "wrong failure");
        }
        check(calls == attempts + 1, "reservation retried");
        check(balances.equals(before), "balances changed");
        check(state.allContracts().equals(existing), "contracts changed");
        check(state.openContractsForCreator(creator) == existing.size(), "slot consumed");
    }

    private Contract create(long reward, boolean fail) {
        var before = state.allContracts();
        return state.createItemDelivery(creator, "player", "minecraft:stone", 5L, reward, (from, to, amount) -> {
            calls++;
            check(state.allContracts().equals(before), "published before transfer");
            check(state.openContractsForCreator(creator) == before.size(), "slot occupied before transfer");
            check(from.equals(creator) && !balances.containsKey(to) && amount == reward, "transfer arguments");
            long available = balances.get(from);
            if (available < amount) {
                throw new IllegalStateException("insufficient funds");
            }
            if (fail) {
                throw new IllegalStateException("transfer error");
            }
            balances.put(from, available - amount);
            balances.put(to, amount);
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
