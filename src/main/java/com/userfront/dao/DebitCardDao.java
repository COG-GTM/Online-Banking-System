package com.userfront.dao;

import org.springframework.data.repository.CrudRepository;

import com.userfront.domain.DebitCard;
import com.userfront.domain.User;

public interface DebitCardDao extends CrudRepository<DebitCard, Long> {

    DebitCard findByUser(User user);
}
