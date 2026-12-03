package com.ltm.factory;

import com.ltm.repository.SQLAccountRepository;
import com.ltm.repository.AccountRepository;
import com.ltm.repository.NoSQLAccountRepository;

public class AccountRepositoryFactory {
    
    public static AccountRepository getAccountRepository(String type) {
        if ("SQL".equalsIgnoreCase(type)) {
            return new SQLAccountRepository();
        }
        if ("NoSQL".equalsIgnoreCase(type)) {
            return new NoSQLAccountRepository();
        }
        throw new IllegalArgumentException("Unknown repository type: " + type);
    }

}
