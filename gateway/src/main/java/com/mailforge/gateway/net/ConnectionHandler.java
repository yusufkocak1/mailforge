package com.mailforge.gateway.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;

public interface ConnectionHandler {

    void handle(BufferedReader in, Writer out) throws IOException;
}
