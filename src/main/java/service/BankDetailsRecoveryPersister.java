package service;

import entity.BankDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import repository.BankDetailsRepository;

// Separate bean, on purpose. submitBankDetails() is @Transactional — if we save the
// "recovered/cleared" state and then throw a BadRequestException from inside that same
// transactional method, Spring rolls the WHOLE transaction back on the way out,
// silently undoing the save we just made. REQUIRES_NEW here commits this save in its
// own transaction immediately, so it survives regardless of what the caller does next.
@Service
public class BankDetailsRecoveryPersister {

    private final BankDetailsRepository bankDetailsRepository;

    public BankDetailsRecoveryPersister(BankDetailsRepository bankDetailsRepository) {
        this.bankDetailsRepository = bankDetailsRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persist(BankDetails bank) {
        bankDetailsRepository.save(bank);
    }
}