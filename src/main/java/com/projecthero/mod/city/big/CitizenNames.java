package com.projecthero.mod.city.big;

/** Names for a City's villagers. Only ever add at the end: a citizen remembers the number of theirs. */
final class CitizenNames {
	private static final String[] FIRST = ("Ada Alma Amir Anton Aria Arlo Asha Astrid Basil Bea Benno Bianca Boris Bram Callum Carmen Cedric Chen Clara Cora Dalia Dario Dina Dora Edgar "
			+ "Eli Elsa Emil Esme Ezra Fatima Felix Finn Flora Freya Gia Gideon Greta Gus Hana Harvey Hazel Hugo Ida Igor Ines Iris Ivo Jada Jasper Jonas June Kai Karim Keiko Klara Kofi "
			+ "Lars Leila Lena Leo Lina Lola Luca Mabel Mara Marcus Mateo Maya Milo Mina Moses Nadia Naomi Nico Nina Noor Olga Olive Omar Oscar Otto Pablo Pearl Petra Priya Quinn Rafael "
			+ "Ravi Rosa Ruben Ruth Sadie Samir Selma Silas Sofia Stella Sven Tara Theo Tilda Tomas Uma Vera Victor Viola Walter Wanda Willa Yara Yusuf Zara Zeno").split(" ");
	private static final String[] LAST = ("Abbott Acker Baker Banks Barley Bell Bishop Blum Brandt Brook Byrne Carver Castillo Chandler Cole Cooper Cruz Dahl Dalton Diaz Doyle Drake Dunn "
			+ "Ellis Falk Farrow Fletcher Flint Frost Garcia Glover Grant Greene Hale Hart Hayes Holm Hopper Hughes Ito Jansson Keller Kim Knox Kowalski Lane Larkin Lopez Lund Marsh Mason "
			+ "Mercer Miller Moreau Moss Nakamura Nash Novak Okafor Olsen Ortiz Park Patel Pike Porter Quill Ramos Reed Rhodes Rossi Sato Sawyer Shaw Silva Singh Slater Stone Sutter "
			+ "Tanner Thorne Turner Vance Vega Wade Walsh Ward Weaver Webb West Wilder Winter Wolfe Wood Young Zhao Ziegler").split(" ");

	private CitizenNames() {
	}

	static int firsts() {
		return FIRST.length;
	}

	static int lasts() {
		return LAST.length;
	}

	static String full(int first, int last) {
		return FIRST[Math.floorMod(first, FIRST.length)] + " " + LAST[Math.floorMod(last, LAST.length)];
	}
}
