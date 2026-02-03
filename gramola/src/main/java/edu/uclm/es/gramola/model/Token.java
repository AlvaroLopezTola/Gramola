package edu.uclm.es.gramola.model;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.Entity;
@Entity
public class Token {
    @Id @Column(length = 36)
     private String id;
    private long creationTime;
    private long useTime=0;



 public Token() {
        this.id = java.util.UUID.randomUUID().toString();
        this.creationTime = System.currentTimeMillis();
    }
    public void use() {
        this.useTime = System.currentTimeMillis();
    }
    public boolean isUsed() {
        return this.useTime != 0;
    }
    public String getId() {
        return this.id;
    }

    public long getCreationTime() {
        return this.creationTime;
    }
    public void setId(String id) {
        this.id = id;
    }
    public void setCreationTime(long creationTime) {
        this.creationTime = creationTime;

    }

public long getUseTime() {
        return this.useTime;
    }
    public void setUseTime(long useTime) {
        this.useTime = useTime;
    }
}
