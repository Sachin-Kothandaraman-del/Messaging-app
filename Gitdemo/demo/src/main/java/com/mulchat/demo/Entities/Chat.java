package com.mulchat.demo.Entities;

import java.util.List;
import java.util.ArrayList;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonIdentityReference;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;
import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;

@Entity
@Table(name = "CHAT")
@JsonIdentityInfo(
    generator = ObjectIdGenerators.PropertyGenerator.class,
    property = "id",
    scope = Chat.class
)
public class Chat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    @Column(name = "NAME", nullable = false)
    private String name;

    @Column(name = "IS_GROUP", nullable = false)
    private Boolean isGroup = false;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "chat_members",
        joinColumns = @JoinColumn(name = "chat_id", nullable = false),
        inverseJoinColumns = @JoinColumn(name = "user_id", nullable = false)
    )
    @JsonIdentityReference(alwaysAsId = true)
    private List<Users> members = new ArrayList<>();

    @OneToMany(mappedBy = "chat", fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Message> messages = new ArrayList<>();

    public Chat(Long id, String name, Boolean isGroup, List<Users> members) {
        this.id = id;
        this.name = name;
        this.isGroup = isGroup;
        setMembers(members != null ? members : new ArrayList<>());
    }

    public Chat() {
        this.members = new ArrayList<>();
        this.isGroup = false;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Boolean getIsGroup() {
        return isGroup;
    }

    public void setIsGroup(Boolean isGroup) {
        this.isGroup = isGroup;
    }

    public List<Users> getMembers() {
        return members;
    }

    public void setMembers(List<Users> members) {
        this.members = members != null ? new ArrayList<>(members) : new ArrayList<>();
        // Note: Bidirectional relationship update is handled by Hibernate through the join table
        // Explicitly updating user.getChats() here can cause transaction issues
    }

    public void addMember(Users user) {
        if (this.members == null) {
            this.members = new ArrayList<>();
        }
        if (!this.members.contains(user)) {
            this.members.add(user);
            if (!user.getChats().contains(this)) {
                user.getChats().add(this);
            }
        }
    }

    public void removeMember(Users user) {
        if (this.members != null) {
            this.members.remove(user);
            if (user.getChats().contains(this)) {
                user.getChats().remove(this);
            }
        }
    }

    public List<Message> getMessages() {
        return messages;
    }

    public void setMessages(List<Message> messages) {
        this.messages = messages;
    }

    @Override
    public String toString() {
        return "Chat [id=" + id + ", name=" + name + ", isGroup=" + isGroup + ", members=" + members + ", getId()="
                + getId() + ", getIsGroup()=" + getIsGroup() + ", getMembers()=" + getMembers() + ", getName()="
                + getName() + ", hashCode()=" + hashCode() + ", getClass()=" + getClass() + ", toString()="
                + super.toString() + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        Chat other = (Chat) obj;
        if (id == null) {
            if (other.id != null)
                return false;
        } else if (!id.equals(other.id))
            return false;
        if (name == null) {
            if (other.name != null)
                return false;
        } else if (!name.equals(other.name))
            return false;
        if (isGroup == null) {
            if (other.isGroup != null)
                return false;
        } else if (!isGroup.equals(other.isGroup))
            return false;
        if (members == null) {
            if (other.members != null)
                return false;
        } else if (!members.equals(other.members))
            return false;
        return true;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((id == null) ? 0 : id.hashCode());
        result = prime * result + ((name == null) ? 0 : name.hashCode());
        result = prime * result + ((isGroup == null) ? 0 : isGroup.hashCode());
        result = prime * result + ((members == null) ? 0 : members.hashCode());
        return result;
    }

    // Getters and Setters
}
