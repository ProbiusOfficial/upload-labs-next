package main

import (
	"encoding/gob"
	"log"
	"os"
)

type accountProfile struct {
	Name  string
	Path  string
	Power string
}

func main() {
	if len(os.Args) != 2 {
		log.Fatal("usage: loom-forge <output>")
	}
	file, err := os.Create(os.Args[1])
	if err != nil {
		log.Fatal(err)
	}
	defer file.Close()
	profile := accountProfile{Name: "Loom Operator", Path: "/data/loom", Power: "admin"}
	if err := gob.NewEncoder(file).Encode(profile); err != nil {
		log.Fatal(err)
	}
}
