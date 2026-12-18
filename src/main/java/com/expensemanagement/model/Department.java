package com.expensemanagement.model;
import java.time.LocalDateTime;
public class Department {
	
private long id;
private String name;
private String description;
private boolean active;
private LocalDateTime createdAt;

public Department() {
}

public long getId() {
	return id;
}

public String getName() {
	return name;
}

public String getDescription() {
	return description;
}

public boolean isActive() {
	return active;
}

public LocalDateTime getCreatedAt() {
	return createdAt;
}

public void setId(long id) {
	this.id = id;
}

public void setName(String name) {
	this.name = name;
}

public void setDescription(String description) {
	this.description = description;
}

public void setActive(boolean active) {
	this.active = active;
}

public void setCreatedAt(LocalDateTime createdAt) {
	this.createdAt = createdAt;
}

}
