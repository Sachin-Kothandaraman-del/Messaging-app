import React, { useState, useEffect } from 'react';
import axios from 'axios';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

function WebController() {
    const isChatSelected = true; // Declare and initialize the 'isChatSelected' variable
    const [error, setError] = useState(null); // Declare and initialize the 'error' state
    const [messages, setMessages] = useState([]); // Declare and initialize the 'messages' state
    const chatId = 'your_chat_id'; // Declare and initialize the 'chatId' variable

    useEffect(() => {
        let client;

        if (isChatSelected) {
            const socket = new SockJS('http://localhost:8080/ws');
            client = new Client({
                webSocketFactory: () => socket,
                reconnectDelay: 5000,
                debug: (str) => console.log(str),
                onConnect: () => {
                    console.log('Connected to WebSocket');
                    client.subscribe(`/topic/chat/${chatId}`, (message) => {
                        const newMessage = JSON.parse(message.body);
                        setMessages((prevMessages) => [...prevMessages, newMessage]);
                    });
                },
                onStompError: (frame) => {
                    console.error('Broker reported error: ' + frame.headers['message']);
                    console.error('Additional details: ' + frame.body);
                    setError('WebSocket connection failed.');
                }
            });

            client.activate();
        }

        return () => {
            if (client) {
                client.deactivate();
            }
        };
    }, [isChatSelected, chatId]);

    return (
        // Your component JSX code here
        <div></div> // Add a placeholder expression or component here
    );
}

export default WebController;
