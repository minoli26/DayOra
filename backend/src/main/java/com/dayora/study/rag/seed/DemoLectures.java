package com.dayora.study.rag.seed;

/** Text of the two demo lecture PDFs, written for DayOra. One array per page: heading, then paragraphs. */
final class DemoLectures {

    private DemoLectures() {
    }

    static final String[][] ARCHITECTURE = {
            {"SE2020 Software Architecture - Lecture 05: Architectural Styles",
                    "This lecture introduces the most common architectural styles and the quality attributes that "
                            + "guide the choice between them.",
                    "Software architecture is the set of significant decisions about how a system is organised into "
                            + "components, how those components interact, and which constraints they follow.",
                    "A quality attribute is a measurable property of a system, such as performance, availability, "
                            + "security or modifiability, that shows how well the system serves its stakeholders.",
                    "An architectural style is a named family of designs that share the same kinds of components, "
                            + "connectors and constraints. Choosing a style early makes many later decisions easier.",
                    "Coupling is the degree to which one component depends on the internals of another. Low coupling "
                            + "lets teams change one part of the system without breaking the others.",
                    "Cohesion is the degree to which the responsibilities inside one component belong together. "
                            + "High cohesion and low coupling are the two goals of good modular design."},
            {"Layered and Client-Server Styles",
                    "A layered architecture is a style in which the system is split into horizontal layers, and each "
                            + "layer only uses the services of the layer directly below it.",
                    "A typical web application has a presentation layer, a business logic layer and a data access "
                            + "layer. The presentation layer never talks to the database directly.",
                    "The client-server style divides work between clients that request services and a server that "
                            + "provides them over a network. Browsers and mobile apps are common clients.",
                    "A modular monolith is a single deployable application whose code is divided into strongly "
                            + "separated modules that communicate only through public interfaces or events.",
                    "Layers improve modifiability and testability, but every request passes through several layers, "
                            + "which can add latency when the layers are not designed carefully."},
            {"Microservices and Event-Driven Architecture",
                    "Microservices are small, independently deployable services that each own their data and are "
                            + "organised around a business capability.",
                    "An API gateway is a single entry point that routes client requests to the right microservice "
                            + "and handles cross-cutting concerns such as authentication and rate limiting.",
                    "Event-driven architecture is a style in which components communicate by publishing and "
                            + "reacting to events instead of calling each other directly.",
                    "A message broker is a middleware component that receives events from producers and delivers "
                            + "them to consumers, for example RabbitMQ or Apache Kafka.",
                    "Eventual consistency means that copies of data in different services may differ for a short "
                            + "time but become consistent once all events have been processed.",
                    "Microservices improve independent deployment and scalability, but they add network failures, "
                            + "distributed data and more complex monitoring."},
            {"Patterns Inside the Architecture",
                    "The Model-View-Controller pattern separates the data (model), the user interface (view) and the "
                            + "input handling (controller) so that each can change on its own.",
                    "Dependency injection is a technique in which an object receives the objects it needs from the "
                            + "outside instead of creating them itself, which makes testing with mocks easy.",
                    "The repository pattern hides data access behind an interface that looks like a collection of "
                            + "domain objects, so business logic does not depend on SQL.",
                    "A circuit breaker stops calling a failing remote service for a while and returns a fallback, "
                            + "so that one slow service does not bring the whole system down.",
                    "Summary: choose the style that best serves the most important quality attributes, and record "
                            + "the reasons in an architecture decision record (ADR)."}
    };

    static final String[][] TREES = {
            {"IT2030 Data Structures & Algorithms - Lecture 06: Trees and Hashing",
                    "A tree is a hierarchical data structure made of nodes connected by edges, with one node chosen "
                            + "as the root and no cycles.",
                    "The height of a tree is the number of edges on the longest path from the root to a leaf. A leaf "
                            + "is a node that has no children.",
                    "A binary tree is a tree in which every node has at most two children, called the left child and "
                            + "the right child."},
            {"Binary Search Trees",
                    "A binary search tree is a binary tree in which every key in the left subtree is smaller than the "
                            + "node's key and every key in the right subtree is larger.",
                    "Searching, inserting and deleting in a balanced binary search tree take O(log n) time, but a "
                            + "tree built from sorted input degenerates into a list and takes O(n) time.",
                    "An in-order traversal visits the left subtree, then the node, then the right subtree, and so "
                            + "returns the keys of a binary search tree in sorted order.",
                    "An AVL tree is a self-balancing binary search tree in which the heights of the two child "
                            + "subtrees of any node differ by at most one; rotations restore the balance."},
            {"Heaps and Priority Queues",
                    "A binary heap is a complete binary tree in which every parent is smaller than or equal to its "
                            + "children (a min-heap), so the smallest element is always at the root.",
                    "A priority queue is an abstract data type that always removes the element with the highest "
                            + "priority first; it is usually implemented with a binary heap.",
                    "Inserting into a heap and removing its minimum both take O(log n) time, because the element "
                            + "moves up or down at most the height of the tree."},
            {"Hash Tables",
                    "A hash table is a data structure that maps keys to values by using a hash function to compute "
                            + "the index of a bucket where the value is stored.",
                    "A hash function is a function that converts a key into an array index; a good hash function "
                            + "spreads keys evenly over the buckets.",
                    "A collision happens when two different keys are mapped to the same bucket.",
                    "Separate chaining resolves collisions by storing all entries of a bucket in a linked list, "
                            + "while open addressing looks for another free slot in the array itself.",
                    "The load factor is the number of stored entries divided by the number of buckets; when it grows "
                            + "too high the table is resized and every key is rehashed.",
                    "With a good hash function and a low load factor, lookups in a hash table take O(1) time on "
                            + "average."}
    };
}
