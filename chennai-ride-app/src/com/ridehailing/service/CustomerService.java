package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CustomerService {

    private final List<Customer> customers = new ArrayList<>();

    public Customer register(String name, String phone, Location initialLocation, String upiId) {
        Customer customer = new Customer(name, phone, initialLocation, upiId);
        customers.add(customer);
        return customer;
    }

    public Customer register(String name, String phone, Location initialLocation, String upiId, Money openingWallet) {
        Customer customer = new Customer(name, phone, initialLocation, upiId, openingWallet);
        customers.add(customer);
        return customer;
    }

    public List<Customer> getAll() {
        return Collections.unmodifiableList(customers);
    }

    public Customer findById(String id) {
        return customers.stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown customer id: " + id));
    }
}
