package com.userfront.erica;

import java.security.SecureRandom;
import java.util.Date;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.userfront.dao.DebitCardDao;
import com.userfront.domain.DebitCard;
import com.userfront.domain.User;

@Service
@Transactional
public class DebitCardService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final DebitCardDao debitCardDao;

    public DebitCardService(DebitCardDao debitCardDao) {
        this.debitCardDao = debitCardDao;
    }

    public DebitCard findOrCreate(User user) {
        DebitCard card = debitCardDao.findByUser(user);
        if (card == null) {
            card = debitCardDao.save(new DebitCard(user, String.format("%04d", RANDOM.nextInt(10000))));
        }
        return card;
    }

    public DebitCard setLocked(User user, boolean locked) {
        DebitCard card = findOrCreate(user);
        card.setLocked(locked);
        card.setLockedAt(locked ? new Date() : null);
        return debitCardDao.save(card);
    }
}
