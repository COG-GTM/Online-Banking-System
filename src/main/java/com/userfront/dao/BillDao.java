package com.userfront.dao;

import java.util.Date;
import java.util.List;

import org.springframework.data.repository.CrudRepository;

import com.userfront.domain.Bill;
import com.userfront.domain.User;

public interface BillDao extends CrudRepository<Bill, Long> {

    List<Bill> findByUserAndDueDateBetweenOrderByDueDateAsc(User user, Date from, Date to);
}
