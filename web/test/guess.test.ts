import { describe, expect, it } from 'vitest'
import { brandOf, guess, pictureOf, readSentence } from '../src/core/guess'
import { STARTERS } from '../src/core/defaults'
const cat = (s: string) => guess(s, 'EXPENSE', STARTERS, [])?.name
describe('guessing', () => {
  it('knows shops by whole words, longest first', () => { expect(brandOf('Zomato order')?.k).toBe('zomato'); expect(brandOf('Uber Eats')?.k).toBe('ubereats'); expect(brandOf('Olive bar')).toBeUndefined(); expect(pictureOf('steak')).toBeUndefined(); expect(pictureOf('चाय')).toBe('🍵') })
  it('picks the category', () => { expect(['Swiggy', 'Chai', 'Zepto', 'auto', 'Myntra', 'Netflix', 'Samosa', 'haircut', 'qwerty'].map(cat)).toEqual(['Eating out', 'Coffee', 'Groceries', 'Transport', 'Shopping', 'Fun & subscriptions', 'Snacks', 'Personal care', 'Other']) })
  it('goes by what you chose last time', () => { const t = { id: '1', type: 'EXPENSE' as const, amount: 1, accountId: 'a', merchant: 'Swiggy', note: '', occurredAt: 1, source: '', createdAt: 1, categoryId: STARTERS[2].id }; expect(guess('swiggy', 'EXPENSE', STARTERS, [t])?.name).toBe('Groceries') })
  it('reads several entries in one line', () => {
    expect(readSentence('Chai 20, auto 120')).toEqual([{ amount: 2000, title: 'Chai', kind: 'EXPENSE', daysAgo: 0 }, { amount: 12000, title: 'Auto', kind: 'EXPENSE', daysAgo: 0 }])
    expect(readSentence('spent 1,250 on groceries yesterday and rent 9k')).toMatchObject([{ amount: 125000, title: 'Groceries', daysAgo: 1 }, { amount: 900000, title: 'Rent' }])
    expect(readSentence('got salary 48000')).toMatchObject([{ kind: 'INCOME', amount: 4800000, title: 'Salary' }]); expect(readSentence('दूध ६०')).toMatchObject([{ amount: 6000, title: 'दूध' }]); expect(readSentence('hello')).toEqual([])
    const short = (s: string) => readSentence(s).map(x => [x.title, x.amount / 100, x.daysAgo])
    expect(short('Dinner 840 auto 120')).toEqual([['Dinner', 840, 0], ['Auto', 120, 0]]); expect(short('zepto 640 yesterday, got salary 52,000')).toEqual([['Zepto', 640, 1], ['Salary', 52000, 0]])
    expect(short('Yesterday chai 20, auto 120')).toEqual([['Chai', 20, 1], ['Auto', 120, 1]]); expect(short('chai and samosa 50')).toEqual([['Chai samosa', 50, 0]]); expect(short('2 coffees 180')).toEqual([['Coffees', 180, 0]]); expect(short('Rent 9.5k')).toEqual([['Rent', 9500, 0]])
    expect(guess('Salary', 'INCOME', STARTERS, [])?.name).toBe('Salary')
  })
})
