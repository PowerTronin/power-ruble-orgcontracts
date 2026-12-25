package ru.powerruble.orgcontracts;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import ru.powerruble.orgcontracts.ContractState.Contract;
import ru.powerruble.orgcontracts.ContractState.ContractStatus;
import ru.powerruble.orgcontracts.ContractState.ContractType;

final class ContractBook {
    int nextId = 1;
    final Map<Integer, Contract> contracts = new HashMap<>();

    @FunctionalInterface
    interface EscrowReservation<E extends Exception> {
        // Return normally only after an atomic transfer of the full reward.
        void reserve(UUID creator, UUID escrow, long amount) throws E;
    }

    <E extends Exception> Contract createItemDelivery(
        UUID creatorId, String creatorName, String itemId, long requiredAmount, long reward,
        EscrowReservation<E> reservation
    ) throws E {
        Instant now = Instant.now();
        Contract contract = new Contract(
            nextId, UUID.randomUUID(), creatorId, creatorName, ContractType.ITEM_DELIVERY,
            ContractStatus.OPEN, itemId, requiredAmount, 0L, reward, now, Optional.empty(), "",
            List.of(now + " created by " + creatorName + ": " + itemId + " x" + requiredAmount + " for " + reward)
        );
        reservation.reserve(contract.creatorId(), contract.escrowAccountId(), contract.reward());
        contracts.put(contract.id(), contract);
        nextId++;
        return contract;
    }

    Optional<Contract> getContract(int id) {
        return Optional.ofNullable(contracts.get(id));
    }

    List<Contract> allContracts() {
        return contracts.values().stream().sorted(Comparator.comparingInt(Contract::id)).toList();
    }

    long openContractsForCreator(UUID creatorId) {
        return contracts.values().stream()
            .filter(contract -> contract.creatorId().equals(creatorId))
            .filter(contract -> contract.status() == ContractStatus.OPEN)
            .count();
    }
}
