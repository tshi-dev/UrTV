/* The people of UrTV's family games: the ONE list of the 40 characters, for the TV and the phones (docs/GAMES-LOOK.md). id: for ever, a phone sends its own; b: the colour behind;
   s: has a skin that takes a tone (not the animals, nor the computer). A new person goes before the falcon. Their pictures are in assets/art/people, written by people_pics.mjs;
   make_art.mjs puts this list, the tones, the cuts and what pictures there are into assets/art/people.json, the file the TV and the phones read. */
export const PEOPLE = [
  { id: 'saad', n: 'سعد', en: 'Saad', b: '#A8342A', s: 1 },
  { id: 'noura', n: 'نورة', en: 'Noura', b: '#C27F1D', s: 1 },
  { id: 'majed', n: 'ماجد', en: 'Majed', b: '#22577A', s: 1 },
  { id: 'reem', n: 'ريم', en: 'Reem', b: '#2F6DB0', s: 1 },
  { id: 'fahd', n: 'فهد', en: 'Fahad', b: '#4B3A7A', s: 1 },
  { id: 'lama', n: 'لمى', en: 'Lama', b: '#C94F78', s: 1 },
  { id: 'jad', n: 'الجد', en: 'Grandpa', b: '#7A431A', s: 1 },
  { id: 'jaddah', n: 'الجدة', en: 'Grandma', b: '#1C8077', s: 1 },
  { id: 'haya', n: 'هيا', en: 'Haya', b: '#6A4AA8', s: 1 },
  { id: 'sultan', n: 'سلطان', en: 'Sultan', b: '#17140F', s: 1 },
  { id: 'aboudi', n: 'عبودي', en: 'Aboudi', b: '#2F6DB0', s: 1 },
  { id: 'lulwa', n: 'لولوة', en: 'Lulwa', b: '#B8432E', s: 1 },
  { id: 'turki', n: 'تركي', en: 'Turki', b: '#26304D', s: 1 },
  { id: 'shouq', n: 'شوق', en: 'Shouq', b: '#C27F1D', s: 1 },
  { id: 'khalid', n: 'خالد', en: 'Khalid', b: '#8A4B5E', s: 1 },
  { id: 'joud', n: 'جود', en: 'Joud', b: '#5AA9F0', s: 1 },
  { id: 'muhandis', n: 'المهندس', en: 'The engineer', b: '#D97B1E', s: 1 },
  { id: 'fannan', n: 'الفنان', en: 'The artist', b: '#2C8C86', s: 1 },
  { id: 'chef', n: 'الشيف', en: 'The chef', b: '#A8342A', s: 1 },
  { id: 'doctor', n: 'الدكتور', en: 'The doctor', b: '#2F6DB0', s: 1 },
  { id: 'captain', n: 'الكابتن', en: 'The pilot', b: '#4B3A7A', s: 1 },
  { id: 'itfai', n: 'الإطفائي', en: 'The firefighter', b: '#E0A21F', s: 1 },
  { id: 'sayyad', n: 'الصياد', en: 'The fisherman', b: '#1C8077', s: 1 },
  { id: 'mikaniki', n: 'الميكانيكي', en: 'The mechanic', b: '#55585E', s: 1 },
  { id: 'hakam', n: 'الحكم', en: 'The referee', b: '#3B5BA5', s: 1 },
  { id: 'mandoob', n: 'المندوب', en: 'The courier', b: '#C94F78', s: 1 },
  { id: 'muallima', n: 'المعلمة', en: 'The teacher', b: '#6A4AA8', s: 1 },
  { id: 'raida', n: 'رائدة الفضاء', en: 'The astronaut', b: '#17243F', s: 1 },
  { id: 'nasser', n: 'ناصر', en: 'Nasser', b: '#4E7488', s: 1 },
  { id: 'maryam', n: 'مريم', en: 'Maryam', b: '#C9963C', s: 1 },
  { id: 'hamza', n: 'حمزة', en: 'Hamza', b: '#7B5A78', s: 1 },
  { id: 'salma', n: 'سلمى', en: 'Salma', b: '#CF8A5E', s: 1 },
  { id: 'saeed', n: 'سعيد', en: 'Saeed', b: '#5F6F94', s: 1 },
  { id: 'nouf', n: 'نوف', en: 'Nouf', b: '#8C6BA6', s: 1 },
  { id: 'yousef', n: 'يوسف', en: 'Yousef', b: '#D9A05B', s: 1 },
  { id: 'sara', n: 'سارة', en: 'Sara', b: '#7FB0C9', s: 1 },
  { id: 'saqr', n: 'الصقر', en: 'The falcon', b: '#C98A5C' },
  { id: 'jamal', n: 'الجمل', en: 'The camel', b: '#5AA9F0' },
  { id: 'qattu', n: 'القطو', en: 'The cat', b: '#8E7CC3' },
  { id: 'computer', n: 'الكمبيوتر', en: 'The computer', b: '#55585E' },
];
/** the skin tones a phone can choose, light to dark (GamePeople.TONES counts them) */
export const TONES = ['#F0CDAE', '#E8B88E', '#D29A6C', '#B47848', '#8A5633', '#5F3A24'];
/** the three cuts of one picture, [x, y, w, h] of it, all in the same shape (220 x 230 units of GameArt.BOX): s the head for small places, b head and chest, h the whole half figure */
export const CUTS = { s: [.23, .04, .54, .5645], b: [.115, .035, .77, .805], h: [.04, .025, .92, .9618] };
